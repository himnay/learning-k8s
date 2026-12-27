package com.org.k8s.order;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// server "/": Swagger UI sends its requests to the address in the browser, so it also works through the Ingress
@OpenAPIDefinition(info = @Info(title = "order-service", version = "1.0", description = "The orders of the shop, and on request the product of each of them"),
        servers = @Server(url = "/"))
@ConfigurationPropertiesScan
@SpringBootApplication
public class OrderApplication {

    static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
