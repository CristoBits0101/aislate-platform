package com.aislate.billing.common.events;

import java.time.Instant;
import java.util.UUID;

/** Contract: {@code contracts/events/llm.tokens-consumed.v1.schema.json}. */
public record TokensConsumedPayload(
        UUID userId,
        UUID conversationId,
        String model,
        String provider,
        long inputTokens,
        long outputTokens,
        Instant consumedAt) {
}
