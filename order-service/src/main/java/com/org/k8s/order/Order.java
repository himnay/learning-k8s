package com.org.k8s.order;

import java.time.Instant;

public record Order(long id, long productId, int quantity, Instant createdAt) {
}
