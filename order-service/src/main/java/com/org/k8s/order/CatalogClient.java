package com.org.k8s.order;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Calls catalog-service. Its address is the name of a Kubernetes Service; the cluster's DNS knows it. */
@Component
class CatalogClient {

    private static final Logger log = LoggerFactory.getLogger(CatalogClient.class);

    private final RestClient restClient;

    CatalogClient(RestClient.Builder builder, @Value("${shop.catalog-service.url}") String url,
                  @Value("${shop.catalog-service.timeout}") Duration timeout) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(timeout).build();
        var requestFactory = new JdkClientHttpRequestFactory(http);
        requestFactory.setReadTimeout(timeout);
        this.restClient = builder.baseUrl(url).requestFactory(requestFactory).build();
    }

    /** Empty when catalog-service doesn't answer: the orders are still worth showing. */
    Optional<ProductsReply> findAll() {
        try {
            // without "expand": otherwise the two services would call each other forever
            return Optional.ofNullable(restClient.get().uri("/api/products").retrieve().body(ProductsReply.class));
        } catch (RestClientException e) {
            log.warn("catalog-service did not answer: {}", e.getMessage());
            return Optional.empty();
        }
    }

    record ProductsReply(Instance servedBy, List<Product> products) {
    }

    record Product(long id, String name, BigDecimal price) {
    }
}
