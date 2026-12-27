package com.org.k8s.catalog;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Calls order-service. Its address is the name of a Kubernetes Service; the cluster's DNS knows it. */
@Component
class OrderClient {

    private static final Logger log = LoggerFactory.getLogger(OrderClient.class);

    private final RestClient restClient;

    OrderClient(RestClient.Builder builder, @Value("${shop.order-service.url}") String url,
                @Value("${shop.order-service.timeout}") Duration timeout) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(timeout).build();
        var requestFactory = new JdkClientHttpRequestFactory(http);
        requestFactory.setReadTimeout(timeout);
        this.restClient = builder.baseUrl(url).requestFactory(requestFactory).build();
    }

    /** Empty when order-service doesn't answer: the products are still worth showing. */
    Optional<OrdersReply> findAll() {
        try {
            // without "expand": otherwise the two services would call each other forever
            return Optional.ofNullable(restClient.get().uri("/api/orders").retrieve().body(OrdersReply.class));
        } catch (RestClientException e) {
            log.warn("order-service did not answer: {}", e.getMessage());
            return Optional.empty();
        }
    }

    record OrdersReply(Instance servedBy, List<Order> orders) {
    }

    record Order(long id, long productId, int quantity, Instant createdAt) {
    }
}
