package com.aislate.learning.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Something meaningful that happened inside the domain.
 *
 * <p>The accessors match the platform event envelope contract
 * ({@code contracts/events/envelope.schema.json}): every event carries a
 * unique id used for consumer-side idempotency, a versioned type, the moment
 * it occurred and the aggregate that emitted it.</p>
 */
public interface DomainEvent {

    /** Unique event identifier, the idempotency key for consumers. */
    UUID eventId();

    /** Versioned event type, e.g. {@code learning.card-reviewed.v1}. */
    String eventType();

    /** Moment the fact occurred in the domain. */
    Instant occurredAt();

    /** Identifier of the aggregate that emitted the event. */
    String aggregateId();
}
