package com.peersphere.identity.auth;

import com.peersphere.identity.user.UserResponse;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
