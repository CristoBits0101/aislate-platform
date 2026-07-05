package com.aislate.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aislate.identity.application.fake.FakePasswordHasher;
import com.aislate.identity.application.fake.FixedClock;
import com.aislate.identity.application.fake.InMemoryUserRepository;
import com.aislate.identity.application.fake.RecordingOutbox;
import com.aislate.identity.application.port.in.RegisterUserUseCase.RegisterUserCommand;
import com.aislate.identity.application.port.in.RegisterUserUseCase.RegisterUserResult;
import com.aislate.identity.domain.event.UserRegistered;
import com.aislate.identity.domain.exception.EmailAlreadyRegisteredException;
import com.aislate.identity.domain.exception.InvalidEmailException;
import com.aislate.identity.domain.exception.WeakPasswordException;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.policy.CompositePasswordPolicy;

/** Unit tests of {@link RegisterUserService} using pure fakes, no mocks. */
class RegisterUserServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-04T10:00:00Z");

    private InMemoryUserRepository userRepository;
    private RecordingOutbox outbox;
    private RegisterUserService service;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        outbox = new RecordingOutbox();
        service = new RegisterUserService(
                userRepository,
                new FakePasswordHasher(),
                outbox,
                new FixedClock(NOW),
                CompositePasswordPolicy.defaultPolicy());
    }

    @Test
    void persistsUserAndAppendsUserRegisteredEventToOutbox() {
        RegisterUserResult result = service.register(
                new RegisterUserCommand("Jane.Doe@Example.com", "Str0ngPass"));

        assertThat(result.email()).isEqualTo("jane.doe@example.com");
        assertThat(result.status()).isEqualTo("ACTIVE");
        assertThat(result.registeredAt()).isEqualTo(NOW);

        assertThat(userRepository.findByEmail(EmailAddress.of("jane.doe@example.com")))
                .hasValueSatisfying(user -> {
                    assertThat(user.id().value()).isEqualTo(result.userId());
                    assertThat(user.password().value()).isEqualTo("hashed:Str0ngPass");
                });

        assertThat(outbox.events()).hasSize(1);
        UserRegistered event = (UserRegistered) outbox.events().get(0);
        assertThat(event.eventType()).isEqualTo("user.registered.v1");
        assertThat(event.userId()).isEqualTo(result.userId());
        assertThat(event.email()).isEqualTo("jane.doe@example.com");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsDuplicateEmail() {
        service.register(new RegisterUserCommand("jane@example.com", "Str0ngPass"));

        assertThatThrownBy(() ->
                service.register(new RegisterUserCommand("JANE@example.com", "Other1Pass")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(outbox.events()).hasSize(1);
    }

    @Test
    void rejectsWeakPasswordBeforeTouchingAnyPort() {
        assertThatThrownBy(() ->
                service.register(new RegisterUserCommand("jane@example.com", "weak")))
                .isInstanceOf(WeakPasswordException.class);
        assertThat(userRepository.count()).isZero();
        assertThat(outbox.events()).isEmpty();
    }

    @Test
    void rejectsInvalidEmail() {
        assertThatThrownBy(() ->
                service.register(new RegisterUserCommand("not-an-email", "Str0ngPass")))
                .isInstanceOf(InvalidEmailException.class);
        assertThat(userRepository.count()).isZero();
    }
}
