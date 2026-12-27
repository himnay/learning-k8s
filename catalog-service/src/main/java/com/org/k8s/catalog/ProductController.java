package com.org.k8s.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    private final JdbcClient jdbcClient;
    private final OrderClient orderClient;
    private final Instance self;

    ProductController(JdbcClient jdbcClient, OrderClient orderClient, Instance self) {
        this.jdbcClient = jdbcClient;
        this.orderClient = orderClient;
        this.self = self;
    }

    @Operation(summary = "All products, from the database")
    @GetMapping("/api/products")
    ProductsResponse products(
            @Parameter(description = "'orders' also calls order-service and adds the orders of each product")
            @RequestParam(required = false) Expand expand) {
        List<Product> products = jdbcClient.sql("select id, name, price from product order by id")
                .query(Product.class).list();
        if (expand == null) {
            return new ProductsResponse(self, null, null, products.stream().map(p -> view(p, null)).toList());
        }
        return orderClient.findAll()
                .map(reply -> {
                    Map<Long, List<OrderClient.Order>> byProduct = reply.orders().stream()
                            .collect(Collectors.groupingBy(OrderClient.Order::productId));
                    return new ProductsResponse(self, reply.servedBy(), null, products.stream()
                            .map(p -> view(p, byProduct.getOrDefault(p.id(), List.of()))).toList());
                })
                .orElseGet(() -> new ProductsResponse(self, null, "order-service is not available",
                        products.stream().map(p -> view(p, null)).toList()));
    }

    private static ProductView view(Product product, List<OrderClient.Order> orders) {
        return new ProductView(product.id(), product.name(), product.price(), orders);
    }

    enum Expand { orders }

    /** @param calledInstance the pod of order-service that answered */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ProductsResponse(Instance servedBy, Instance calledInstance, String warning, List<ProductView> products) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ProductView(long id, String name, BigDecimal price, List<OrderClient.Order> orders) {
    }
}
