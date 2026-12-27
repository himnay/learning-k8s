package com.org.k8s.order;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final JdbcClient jdbcClient;
    private final CatalogClient catalogClient;
    private final Instance self;

    OrderController(JdbcClient jdbcClient, CatalogClient catalogClient, Instance self) {
        this.jdbcClient = jdbcClient;
        this.catalogClient = catalogClient;
        this.self = self;
    }

    @Operation(summary = "All orders, from the database")
    @GetMapping("/api/orders")
    OrdersResponse orders(
            @Parameter(description = "'products' also calls catalog-service and adds the product of each order")
            @RequestParam(required = false) Expand expand) {
        List<Order> orders = jdbcClient.sql("select id, product_id, quantity, created_at from customer_order order by id")
                .query(Order.class).list();
        if (expand == null) {
            return new OrdersResponse(self, null, null, orders.stream().map(o -> view(o, null)).toList());
        }
        return catalogClient.findAll()
                .map(reply -> {
                    Map<Long, CatalogClient.Product> byId = reply.products().stream()
                            .collect(Collectors.toMap(CatalogClient.Product::id, Function.identity()));
                    return new OrdersResponse(self, reply.servedBy(), null,
                            orders.stream().map(o -> view(o, byId.get(o.productId()))).toList());
                })
                .orElseGet(() -> new OrdersResponse(self, null, "catalog-service is not available",
                        orders.stream().map(o -> view(o, null)).toList()));
    }

    private static OrderView view(Order order, CatalogClient.Product product) {
        return new OrderView(order.id(), order.productId(), order.quantity(), order.createdAt(), product);
    }

    enum Expand { products }

    /** @param calledInstance the pod of catalog-service that answered */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record OrdersResponse(Instance servedBy, Instance calledInstance, String warning, List<OrderView> orders) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record OrderView(long id, long productId, int quantity, Instant createdAt, CatalogClient.Product product) {
    }
}
