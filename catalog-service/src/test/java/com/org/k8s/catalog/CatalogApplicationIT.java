package com.org.k8s.catalog;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole service with a real PostgreSQL. A small HTTP server plays order-service. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class CatalogApplicationIT {

    private static final String REPLY = """
            {"servedBy":{"pod":"order-pod","node":"n","environment":"test"},"orders":[{"id":7,"productId":1,"quantity":2,"createdAt":"2026-01-01T00:00:00Z"}]}""";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19.0-alpine");

    private static final HttpServer OTHER_SERVICE = startOtherService();
    private static volatile int otherStatus;
    private static volatile String lastQuery;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private Environment environment;

    @DynamicPropertySource
    static void otherServiceUrl(DynamicPropertyRegistry registry) {
        registry.add("shop.order-service.url", () -> "http://localhost:" + OTHER_SERVICE.getAddress().getPort());
        registry.add("shop.order-service.timeout", () -> "500ms");
    }

    @BeforeEach
    void otherServiceWorks() {
        otherStatus = 200;
        lastQuery = null;
    }

    @AfterAll
    static void stopOtherService() {
        OTHER_SERVICE.stop(0);
    }

    @Test
    void readsTheDatabase() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servedBy.pod").value("local"))
                .andExpect(jsonPath("$.products[0].name").value("Keyboard"))
                .andExpect(jsonPath("$.products[0].orders").doesNotExist());
    }

    @Test
    void addsTheAnswerOfTheOtherService() throws Exception {
        mvc.perform(get("/api/products").param("expand", "orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products.length()").value(3))
                .andExpect(jsonPath("$.products[0].orders[0].id").value(7))
                .andExpect(jsonPath("$.products[2].orders.length()").value(0))
                .andExpect(jsonPath("$.calledInstance.pod").value("order-pod"));
        assertThat(lastQuery).as("the inner call must not expand, or the services call each other forever").isNull();
    }

    @Test
    void stillAnswersWhenTheOtherServiceFails() throws Exception {
        otherStatus = 503;
        mvc.perform(get("/api/products").param("expand", "orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value("order-service is not available"))
                .andExpect(jsonPath("$.products.length()").value(3));
    }

    @Test
    void stillAnswersWhenTheOtherServiceIsTooSlow() throws Exception {
        otherStatus = SLOW;
        mvc.perform(get("/api/products").param("expand", "orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value("order-service is not available"));
    }

    @Test
    void rejectsUnknownExpand() throws Exception {
        mvc.perform(get("/api/products").param("expand", "nonsense")).andExpect(status().isBadRequest());
    }

    @Test
    void publishesItsApiDescription() throws Exception {
        mvc.perform(get("/api/products/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/products'].get").exists())
                .andExpect(jsonPath("$.servers[0].url").value("/"));
    }

    @Test
    void probesAnswerOnTheManagementPortWithoutTheDatabase() throws Exception {
        for (String probe : new String[] {"liveness", "readiness"}) {
            HttpResponse<String> response = managementGet("/actuator/health/" + probe);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains("UP").doesNotContain("db");
        }
    }

    private HttpResponse<String> managementGet(String path) throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty("local.management.port") + path);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private static final int SLOW = -1;

    private static HttpServer startOtherService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/orders", exchange -> {
                lastQuery = exchange.getRequestURI().getQuery();
                if (otherStatus == SLOW) {
                    sleep(1500);
                }
                byte[] body = REPLY.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(otherStatus == SLOW ? 200 : otherStatus, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
