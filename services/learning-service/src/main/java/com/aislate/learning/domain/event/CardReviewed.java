package com.aislate.learning.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted after every card review, carrying the payload of the
 * {@code learning.card-reviewed.v1} contract
 * ({@code contracts/events/learning.card-reviewed.v1.schema.json}).
 */
public record CardReviewed(
        UUID eventId,
        UUID userId,
        UUID deckId,
        UUID cardId,
        int quality,
        Instant nextDueAt,
        Instant reviewedAt) implements DomainEvent {

    public static final String EVENT_TYPE = "learning.card-reviewed.v1";

    public CardReviewed {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(deckId, "deckId must not be null");
        Objects.requireNonNull(cardId, "cardId must not be null");
        Objects.requireNonNull(nextDueAt, "nextDueAt must not be null");
        Objects.requireNonNull(reviewedAt, "reviewedAt must not be null");
    }

    /** Factory assigning a fresh event id. */
    public static CardReviewed of(
            UUID userId, UUID deckId, UUID cardId, int quality, Instant nextDueAt, Instant reviewedAt) {
        return new CardReviewed(UUID.randomUUID(), userId, deckId, cardId, quality, nextDueAt, reviewedAt);
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public Instant occurredAt() {
        return reviewedAt;
    }

    /** Events are keyed by deck so reviews of one deck stay ordered. */
    @Override
    public String aggregateId() {
        return deckId.toString();
    }
}
