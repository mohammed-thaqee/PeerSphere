package com.peersphere.identity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("peersphere.admin")
public record AdminProperties(String email, String password) {
}
