package com.aislate.identity.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.identity.application.exception.InvalidRefreshTokenException;
import com.aislate.identity.application.port.in.RefreshTokenUseCase;
import com.aislate.identity.application.port.in.TokenPair;
import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort.RefreshTokenRecord;
import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/**
 * Rotates a refresh token.
 *
 * <p>The presented token is looked up by its SHA-256 fingerprint, revoked and
 * replaced by a brand new pair. Reuse of a rotated token therefore fails,
 * which is the standard defence against replayed refresh tokens.</p>
 */
@Service
@Transactional
public class RefreshTokenService implements RefreshTokenUseCase {

    private final RefreshTokenStorePort refreshTokenStore;
    private final UserRepositoryPort userRepository;
    private final TokenPairFactory tokenPairFactory;
    private final ClockPort clock;

    public RefreshTokenService(
            RefreshTokenStorePort refreshTokenStore,
            UserRepositoryPort userRepository,
            TokenPairFactory tokenPairFactory,
            ClockPort clock) {
        this.refreshTokenStore = refreshTokenStore;
        this.userRepository = userRepository;
        this.tokenPairFactory = tokenPairFactory;
        this.clock = clock;
    }

    @Override
    public TokenPair refresh(RefreshTokenCommand command) {
        if (command.refreshToken() == null || command.refreshToken().isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        String tokenHash = TokenFingerprint.sha256Hex(command.refreshToken());
        RefreshTokenRecord stored = refreshTokenStore.findByTokenHash(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);
        if (!stored.isUsable(clock.now())) {
            throw new InvalidRefreshTokenException();
        }
        refreshTokenStore.revoke(stored.id(), clock.now());
        User user = userRepository.findById(new UserId(stored.userId()))
                .filter(User::isActive)
                .orElseThrow(InvalidRefreshTokenException::new);
        return tokenPairFactory.issueFor(user);
    }
}
