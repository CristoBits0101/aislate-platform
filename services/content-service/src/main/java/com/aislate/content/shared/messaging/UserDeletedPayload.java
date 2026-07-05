package com.aislate.content.shared.messaging;

import java.time.Instant;
import java.util.UUID;

/** Payload of {@code user.deleted.v1}, see {@code contracts/events/user.deleted.v1.schema.json}. */
public record UserDeletedPayload(
        UUID userId,
        Instant requestedAt,
        String reason) {
}
