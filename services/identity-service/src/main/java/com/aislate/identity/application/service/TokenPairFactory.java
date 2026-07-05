package com.aislate.identity.application.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import com.aislate.identity.application.port.in.TokenPair;
import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort.RefreshTokenRecord;
import com.aislate.identity.application.port.out.TokenIssuerPort;
import com.aislate.identity.application.port.out.TokenIssuerPort.IssuedAccessToken;
import com.aislate.identity.domain.model.User;

/**
 * Issues an access/refresh token pair for an authenticated user.
 *
 * <p>The refresh token is a 256-bit random opaque value returned to the
 * client exactly once; only its SHA-256 fingerprint is persisted.</p>
 */
public class TokenPairFactory {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final TokenIssuerPort tokenIssuer;
    private final RefreshTokenStorePort refreshTokenStore;
    private final ClockPort clock;
    private final Duration refreshTokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public TokenPairFactory(
            TokenIssuerPort tokenIssuer,
            RefreshTokenStorePort refreshTokenStore,
            ClockPort clock,
            Duration refreshTokenTtl) {
        this.tokenIssuer = tokenIssuer;
        this.refreshTokenStore = refreshTokenStore;
        this.clock = clock;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    /** Creates the pair and persists the fingerprint of the refresh token. */
    public TokenPair issueFor(User user) {
        IssuedAccessToken accessToken = tokenIssuer.issueFor(user);
        String rawRefreshToken = randomToken();
        refreshTokenStore.store(new RefreshTokenRecord(
                UUID.randomUUID(),
                user.id().value(),
                TokenFingerprint.sha256Hex(rawRefreshToken),
                clock.now().plus(refreshTokenTtl),
                null));
        return TokenPair.bearer(accessToken.token(), accessToken.expiresInSeconds(), rawRefreshToken);
    }

    private String randomToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
