package com.aislate.billing.command.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event raised by {@link QuotaAccount} when consumption crosses the
 * monthly limit. Its shape intentionally matches the payload contract
 * {@code contracts/events/llm.quota-exceeded.v1.schema.json} so it can be
 * serialized into the outbox as-is.
 */
public record QuotaExceeded(
        UUID userId,
        String quotaType,
        long limit,
        long consumed,
        Instant windowEndsAt) {

    public static final String MONTHLY_TOKENS = "MONTHLY_TOKENS";
}
