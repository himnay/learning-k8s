package com.org.k8s.order;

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

/** The whole service with a real PostgreSQL. A small HTTP server plays catalog-service. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class OrderApplicationIT {

    private static final String REPLY = """
            {"servedBy":{"pod":"catalog-pod","node":"n","environment":"test"},"products":[{"id":1,"name":"Keyboard","price":79.90}]}""";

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
        registry.add("shop.catalog-service.url", () -> "http://localhost:" + OTHER_SERVICE.getAddress().getPort());
        registry.add("shop.catalog-service.timeout", () -> "500ms");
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
        mvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servedBy.pod").value("local"))
                .andExpect(jsonPath("$.orders[0].quantity").value(2))
                .andExpect(jsonPath("$.orders[0].product").doesNotExist());
    }

    @Test
    void addsTheAnswerOfTheOtherService() throws Exception {
        mvc.perform(get("/api/orders").param("expand", "products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders.length()").value(3))
                .andExpect(jsonPath("$.orders[0].product.name").value("Keyboard"))
                .andExpect(jsonPath("$.orders[1].productId").value(2))
                .andExpect(jsonPath("$.calledInstance.pod").value("catalog-pod"));
        assertThat(lastQuery).as("the inner call must not expand, or the services call each other forever").isNull();
    }

    @Test
    void stillAnswersWhenTheOtherServiceFails() throws Exception {
        otherStatus = 503;
        mvc.perform(get("/api/orders").param("expand", "products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value("catalog-service is not available"))
                .andExpect(jsonPath("$.orders.length()").value(3));
    }

    @Test
    void stillAnswersWhenTheOtherServiceIsTooSlow() throws Exception {
        otherStatus = SLOW;
        mvc.perform(get("/api/orders").param("expand", "products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value("catalog-service is not available"));
    }

    @Test
    void rejectsUnknownExpand() throws Exception {
        mvc.perform(get("/api/orders").param("expand", "nonsense")).andExpect(status().isBadRequest());
    }

    @Test
    void publishesItsApiDescription() throws Exception {
        mvc.perform(get("/api/orders/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/orders'].get").exists())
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
            server.createContext("/api/products", exchange -> {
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
