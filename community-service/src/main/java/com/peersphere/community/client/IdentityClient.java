package com.peersphere.community.client;

import com.peersphere.community.common.ApiException;
import com.peersphere.community.config.IdentityProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Asks the Identity Service about a user over REST, using the caller's own token.
 * The Identity Service owns the data; this service never reads its database.
 */
@Component
public class IdentityClient {

    public record MentorProfile(UUID id, boolean willingToMentor) {
    }

    private final RestClient rest;

    public IdentityClient(IdentityProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.rest = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }

    public Optional<MentorProfile> findProfile(UUID userId, String bearerToken) {
        try {
            Map<String, Object> body = rest.get()
                    .uri("/api/users/{id}", userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() { });
            if (body == null) {
                return Optional.empty();
            }
            return Optional.of(new MentorProfile(userId, Boolean.TRUE.equals(body.get("willingToMentor"))));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The Identity Service is not available");
        }
    }
}
