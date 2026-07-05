package com.aislate.identity.adapter.out.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.domain.model.UserId;

/** Persistence adapter implementing {@link RefreshTokenStorePort}. */
@Component
public class RefreshTokenPersistenceAdapter implements RefreshTokenStorePort {

    private final SpringDataRefreshTokenRepository repository;

    public RefreshTokenPersistenceAdapter(SpringDataRefreshTokenRepository repository) {
        this.repository = repository;
    }

    @Override
    public void store(RefreshTokenRecord token) {
        repository.save(new RefreshTokenJpaEntity(
                token.id(),
                token.userId(),
                token.tokenHash(),
                token.expiresAt(),
                token.revokedAt()));
    }

    @Override
    public Optional<RefreshTokenRecord> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(this::toRecord);
    }

    @Override
    public void revoke(UUID tokenId, Instant revokedAt) {
        repository.findById(tokenId).ifPresent(entity -> {
            entity.setRevokedAt(revokedAt);
            repository.save(entity);
        });
    }

    @Override
    public void revokeAllForUser(UserId userId, Instant revokedAt) {
        repository.revokeAllForUser(userId.value(), revokedAt);
    }

    private RefreshTokenRecord toRecord(RefreshTokenJpaEntity entity) {
        return new RefreshTokenRecord(
                entity.getId(),
                entity.getUserId(),
                entity.getTokenHash(),
                entity.getExpiresAt(),
                entity.getRevokedAt());
    }
}
