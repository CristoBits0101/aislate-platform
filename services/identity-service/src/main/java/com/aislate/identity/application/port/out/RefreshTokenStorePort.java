package com.aislate.identity.application.port.out;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.aislate.identity.domain.model.UserId;

/**
 * Outbound port for persisting refresh tokens.
 *
 * <p>Only SHA-256 fingerprints of tokens are ever stored, so a database leak
 * does not expose usable credentials.</p>
 */
public interface RefreshTokenStorePort {

    void store(RefreshTokenRecord token);

    Optional<RefreshTokenRecord> findByTokenHash(String tokenHash);

    /** Marks a single token as revoked, used for rotation. */
    void revoke(UUID tokenId, Instant revokedAt);

    /** Revokes every live token of a user, used on account deletion. */
    void revokeAllForUser(UserId userId, Instant revokedAt);

    /** Persistence view of a refresh token. */
    record RefreshTokenRecord(
            UUID id,
            UUID userId,
            String tokenHash,
            Instant expiresAt,
            Instant revokedAt) {

        /** A token is usable while it is neither revoked nor expired. */
        public boolean isUsable(Instant now) {
            return revokedAt == null && now.isBefore(expiresAt);
        }
    }
}
