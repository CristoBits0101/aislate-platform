package com.aislate.content.shared.messaging;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Shared event envelope defined in {@code contracts/events/envelope.schema.json}.
 *
 * <p>The payload is kept as a raw tree here; each handler converts it to its
 * typed contract record once the event type is known.
 */
public record EventEnvelope(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        String aggregateId,
        JsonNode payload) {
}
