package com.org.k8s.catalog;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Who answered? In the cluster the values come from the pod itself (Downward API) and from the ConfigMap,
 * so two requests show whether they reached the same pod.
 */
@ConfigurationProperties("shop.instance")
public record Instance(String pod, String node, String environment) {
}
