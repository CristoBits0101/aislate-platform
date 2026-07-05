package com.aislate.billing.common.events;

import java.time.Instant;
import java.util.UUID;

/** Contract: {@code contracts/events/user.deleted.v1.schema.json}. */
public record UserDeletedPayload(UUID userId, Instant requestedAt, String reason) {
}
