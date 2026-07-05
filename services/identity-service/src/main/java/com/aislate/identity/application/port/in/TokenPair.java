package com.aislate.identity.application.port.in;

/**
 * Result of a successful authentication or refresh operation.
 *
 * @param accessToken      short-lived signed JWT
 * @param tokenType        always {@code Bearer}
 * @param expiresInSeconds access token time to live
 * @param refreshToken     opaque single-use refresh token
 */
public record TokenPair(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        String refreshToken) {

    public static TokenPair bearer(String accessToken, long expiresInSeconds, String refreshToken) {
        return new TokenPair(accessToken, "Bearer", expiresInSeconds, refreshToken);
    }
}
