package com.aislate.identity.application.fake;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.domain.model.UserId;

/** Pure in-memory fake of {@link RefreshTokenStorePort}. */
public class InMemoryRefreshTokenStore implements RefreshTokenStorePort {

    private final Map<UUID, RefreshTokenRecord> tokensById = new HashMap<>();

    @Override
    public void store(RefreshTokenRecord token) {
        tokensById.put(token.id(), token);
    }

    @Override
    public Optional<RefreshTokenRecord> findByTokenHash(String tokenHash) {
        return tokensById.values().stream()
                .filter(token -> token.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public void revoke(UUID tokenId, Instant revokedAt) {
        RefreshTokenRecord token = tokensById.get(tokenId);
        if (token != null) {
            tokensById.put(tokenId, new RefreshTokenRecord(
                    token.id(), token.userId(), token.tokenHash(), token.expiresAt(), revokedAt));
        }
    }

    @Override
    public void revokeAllForUser(UserId userId, Instant revokedAt) {
        tokensById.values().stream()
                .filter(token -> token.userId().equals(userId.value()) && token.revokedAt() == null)
                .toList()
                .forEach(token -> revoke(token.id(), revokedAt));
    }

    public List<RefreshTokenRecord> all() {
        return List.copyOf(tokensById.values());
    }
}
