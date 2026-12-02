package com.peersphere.contribution.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("peersphere.jwt")
public record JwtProperties(String issuer, String jwkSetUri) {
}
