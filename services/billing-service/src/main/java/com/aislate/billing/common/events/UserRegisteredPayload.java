package com.aislate.billing.common.events;

import java.time.Instant;
import java.util.UUID;

/** Contract: {@code contracts/events/user.registered.v1.schema.json}. */
public record UserRegisteredPayload(UUID userId, String email, Instant registeredAt) {
}
