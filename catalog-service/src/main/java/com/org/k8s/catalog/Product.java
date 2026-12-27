package com.org.k8s.catalog;

import java.math.BigDecimal;

public record Product(long id, String name, BigDecimal price) {
}
