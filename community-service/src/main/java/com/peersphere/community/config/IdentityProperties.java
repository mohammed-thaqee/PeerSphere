package com.peersphere.community.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("peersphere.identity")
public record IdentityProperties(String baseUrl) {
}
