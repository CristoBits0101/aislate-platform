package com.aislate.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aislate.identity.application.exception.InvalidRefreshTokenException;
import com.aislate.identity.application.fake.FakePasswordHasher;
import com.aislate.identity.application.fake.FakeTokenIssuer;
import com.aislate.identity.application.fake.FixedClock;
import com.aislate.identity.application.fake.InMemoryRefreshTokenStore;
import com.aislate.identity.application.fake.InMemoryUserRepository;
import com.aislate.identity.application.port.in.RefreshTokenUseCase.RefreshTokenCommand;
import com.aislate.identity.application.port.in.TokenPair;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/** Unit tests of the single-use rotation semantics of refresh tokens. */
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-04T10:00:00Z");

    private InMemoryUserRepository userRepository;
    private InMemoryRefreshTokenStore refreshTokenStore;
    private FixedClock clock;
    private TokenPairFactory tokenPairFactory;
    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        refreshTokenStore = new InMemoryRefreshTokenStore();
        clock = new FixedClock(NOW);
        tokenPairFactory = new TokenPairFactory(
                new FakeTokenIssuer(), refreshTokenStore, clock, Duration.ofDays(30));
        service = new RefreshTokenService(refreshTokenStore, userRepository, tokenPairFactory, clock);
    }

    private TokenPair givenAuthenticatedUser() {
        User user = User.register(
                UserId.newId(),
                EmailAddress.of("jane@example.com"),
                new FakePasswordHasher().hash("Str0ngPass"),
                NOW);
        user.pullDomainEvents();
        userRepository.save(user);
        return tokenPairFactory.issueFor(user);
    }

    @Test
    void rotationIssuesNewPairAndRevokesPresentedToken() {
        TokenPair original = givenAuthenticatedUser();

        TokenPair rotated = service.refresh(new RefreshTokenCommand(original.refreshToken()));

        assertThat(rotated.refreshToken()).isNotEqualTo(original.refreshToken());
        assertThat(refreshTokenStore.all()).hasSize(2);

        // The presented token cannot be replayed once rotated
        assertThatThrownBy(() ->
                service.refresh(new RefreshTokenCommand(original.refreshToken())))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void unknownTokenIsRejected() {
        assertThatThrownBy(() ->
                service.refresh(new RefreshTokenCommand("unknown-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        TokenPair original = givenAuthenticatedUser();
        clock.advanceSeconds(Duration.ofDays(31).toSeconds());

        assertThatThrownBy(() ->
                service.refresh(new RefreshTokenCommand(original.refreshToken())))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }
}
