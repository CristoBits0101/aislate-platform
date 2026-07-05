package com.aislate.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aislate.identity.application.exception.InvalidCredentialsException;
import com.aislate.identity.application.fake.FakePasswordHasher;
import com.aislate.identity.application.fake.FakeTokenIssuer;
import com.aislate.identity.application.fake.FixedClock;
import com.aislate.identity.application.fake.InMemoryRefreshTokenStore;
import com.aislate.identity.application.fake.InMemoryUserRepository;
import com.aislate.identity.application.port.in.AuthenticateUserUseCase.AuthenticateUserCommand;
import com.aislate.identity.application.port.in.TokenPair;
import com.aislate.identity.domain.model.DeletionReason;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/** Unit tests of {@link AuthenticateUserService} using pure fakes. */
class AuthenticateUserServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-04T10:00:00Z");

    private InMemoryUserRepository userRepository;
    private InMemoryRefreshTokenStore refreshTokenStore;
    private FakePasswordHasher passwordHasher;
    private AuthenticateUserService service;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        refreshTokenStore = new InMemoryRefreshTokenStore();
        passwordHasher = new FakePasswordHasher();
        TokenPairFactory tokenPairFactory = new TokenPairFactory(
                new FakeTokenIssuer(),
                refreshTokenStore,
                new FixedClock(NOW),
                Duration.ofDays(30));
        service = new AuthenticateUserService(userRepository, passwordHasher, tokenPairFactory);
    }

    private User givenUser(String email, String rawPassword) {
        User user = User.register(
                UserId.newId(),
                EmailAddress.of(email),
                passwordHasher.hash(rawPassword),
                NOW);
        user.pullDomainEvents();
        userRepository.save(user);
        return user;
    }

    @Test
    void wrongPasswordFailsWithInvalidCredentials() {
        givenUser("jane@example.com", "Str0ngPass");

        assertThatThrownBy(() ->
                service.authenticate(new AuthenticateUserCommand("jane@example.com", "WrongPass1")))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(refreshTokenStore.all()).isEmpty();
    }

    @Test
    void unknownEmailFailsWithSameExceptionAsWrongPassword() {
        assertThatThrownBy(() ->
                service.authenticate(new AuthenticateUserCommand("ghost@example.com", "Str0ngPass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void nonActiveUserCannotAuthenticate() {
        User user = givenUser("jane@example.com", "Str0ngPass");
        user.markForDeletion(DeletionReason.USER_REQUEST, NOW);
        userRepository.save(user);

        assertThatThrownBy(() ->
                service.authenticate(new AuthenticateUserCommand("jane@example.com", "Str0ngPass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void successReturnsTokenPairAndStoresOnlyTheRefreshTokenFingerprint() {
        User user = givenUser("jane@example.com", "Str0ngPass");

        TokenPair pair = service.authenticate(
                new AuthenticateUserCommand("jane@example.com", "Str0ngPass"));

        assertThat(pair.accessToken()).isEqualTo("access-token-" + user.id());
        assertThat(pair.tokenType()).isEqualTo("Bearer");
        assertThat(pair.expiresInSeconds()).isEqualTo(FakeTokenIssuer.TTL_SECONDS);
        assertThat(pair.refreshToken()).isNotBlank();

        assertThat(refreshTokenStore.all()).hasSize(1);
        var stored = refreshTokenStore.all().get(0);
        assertThat(stored.userId()).isEqualTo(user.id().value());
        assertThat(stored.tokenHash())
                .isEqualTo(TokenFingerprint.sha256Hex(pair.refreshToken()))
                .isNotEqualTo(pair.refreshToken());
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
        assertThat(stored.revokedAt()).isNull();
    }
}
