package com.aislate.identity.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.aislate.identity.domain.model.DeletionReason;
import com.aislate.identity.domain.model.UserId;

/**
 * Domain event emitted when a user requests account deletion.
 *
 * <p>Maps to the {@code user.deleted.v1} contract where
 * {@code requestedAt} equals {@link #occurredAt()}.</p>
 */
public record UserDeleted(
        UUID eventId,
        UUID userId,
        DeletionReason reason,
        Instant occurredAt) implements DomainEvent {

    public static final String TYPE = "user.deleted.v1";

    public UserDeleted {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static UserDeleted of(UserId userId, DeletionReason reason, Instant occurredAt) {
        return new UserDeleted(UUID.randomUUID(), userId.value(), reason, occurredAt);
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
