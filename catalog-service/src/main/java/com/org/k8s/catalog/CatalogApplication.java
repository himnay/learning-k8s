package com.org.k8s.catalog;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// server "/": Swagger UI sends its requests to the address in the browser, so it also works through the Ingress
@OpenAPIDefinition(info = @Info(title = "catalog-service", version = "1.0", description = "The products of the shop, and on request the orders for each of them"),
        servers = @Server(url = "/"))
@ConfigurationPropertiesScan
@SpringBootApplication
public class CatalogApplication {

    static void main(String[] args) {
        SpringApplication.run(CatalogApplication.class, args);
    }
}
