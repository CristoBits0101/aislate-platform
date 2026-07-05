package com.aislate.identity.adapter.in.web.dto;

/** Response body for the login and refresh endpoints. */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        String refreshToken) {
}
