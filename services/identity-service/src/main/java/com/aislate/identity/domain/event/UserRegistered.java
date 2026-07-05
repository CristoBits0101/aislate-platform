package com.aislate.identity.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.UserId;

/**
 * Domain event emitted when a new user account is registered.
 *
 * <p>Maps to the {@code user.registered.v1} contract where
 * {@code registeredAt} equals {@link #occurredAt()}.</p>
 */
public record UserRegistered(
        UUID eventId,
        UUID userId,
        String email,
        Instant occurredAt) implements DomainEvent {

    public static final String TYPE = "user.registered.v1";

    public UserRegistered {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(email, "email must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static UserRegistered of(UserId userId, EmailAddress email, Instant occurredAt) {
        return new UserRegistered(UUID.randomUUID(), userId.value(), email.value(), occurredAt);
    }

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public String aggregateId() {
        return userId.toString();
    }
}
