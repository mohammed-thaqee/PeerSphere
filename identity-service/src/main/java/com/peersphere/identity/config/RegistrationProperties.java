package com.peersphere.identity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("peersphere.registration")
public record RegistrationProperties(String studentEmailDomain) {
}
