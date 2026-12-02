package com.peersphere.identity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("peersphere.login")
public record LoginProperties(int maxFailedAttempts, Duration lockDuration) {
}
