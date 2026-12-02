package com.peersphere.identity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("peersphere.jwt")
public record JwtProperties(String issuer, Duration accessTokenTtl, String privateKeyPath, String publicKeyPath) {
}
