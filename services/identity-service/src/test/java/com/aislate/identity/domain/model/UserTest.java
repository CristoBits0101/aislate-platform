package com.aislate.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.aislate.identity.domain.event.DomainEvent;
import com.aislate.identity.domain.event.UserDeleted;
import com.aislate.identity.domain.event.UserRegistered;
import com.aislate.identity.domain.exception.UserAlreadyDeletedException;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-07-04T10:00:00Z");

    private User registeredUser() {
        return User.register(
                UserId.newId(),
                EmailAddress.of("jane.doe@example.com"),
                HashedPassword.of("$2a$10$hash"),
                NOW);
    }

    @Test
    void registerCreatesActiveUserWithDefaultRole() {
        User user = registeredUser();

        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isActive()).isTrue();
        assertThat(user.roles()).containsExactly(User.DEFAULT_ROLE);
        assertThat(user.registeredAt()).isEqualTo(NOW);
    }

    @Test
    void registerRecordsUserRegisteredEvent() {
        User user = registeredUser();

        List<DomainEvent> events = user.pullDomainEvents();

        assertThat(events).hasSize(1);
        UserRegistered event = (UserRegistered) events.get(0);
        assertThat(event.eventType()).isEqualTo("user.registered.v1");
        assertThat(event.userId()).isEqualTo(user.id().value());
        assertThat(event.email()).isEqualTo("jane.doe@example.com");
        assertThat(event.occurredAt()).isEqualTo(NOW);
        assertThat(event.aggregateId()).isEqualTo(user.id().toString());
    }

    @Test
    void pullDomainEventsClearsTheBuffer() {
        User user = registeredUser();

        user.pullDomainEvents();

        assertThat(user.pullDomainEvents()).isEmpty();
    }

    @Test
    void markForDeletionTransitionsStatusAndRecordsEvent() {
        User user = registeredUser();
        user.pullDomainEvents();

        Instant later = NOW.plusSeconds(60);
        user.markForDeletion(DeletionReason.USER_REQUEST, later);

        assertThat(user.status()).isEqualTo(UserStatus.PENDING_DELETION);
        assertThat(user.isActive()).isFalse();
        List<DomainEvent> events = user.pullDomainEvents();
        assertThat(events).hasSize(1);
        UserDeleted event = (UserDeleted) events.get(0);
        assertThat(event.eventType()).isEqualTo("user.deleted.v1");
        assertThat(event.reason()).isEqualTo(DeletionReason.USER_REQUEST);
        assertThat(event.occurredAt()).isEqualTo(later);
    }

    @Test
    void markForDeletionTwiceThrows() {
        User user = registeredUser();
        user.markForDeletion(DeletionReason.USER_REQUEST, NOW);

        assertThatThrownBy(() -> user.markForDeletion(DeletionReason.ADMIN_ACTION, NOW))
                .isInstanceOf(UserAlreadyDeletedException.class);
    }

    @Test
    void disableBlocksAnActiveUser() {
        User user = registeredUser();

        user.disable();

        assertThat(user.status()).isEqualTo(UserStatus.DISABLED);
        assertThat(user.isActive()).isFalse();
    }
}
