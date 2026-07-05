package com.aislate.billing.testsupport;

import java.time.Instant;
import java.util.UUID;

import com.aislate.billing.common.EventEnvelope;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/** Test builders for contract-shaped event envelopes. */
public final class Events {

    public static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .build();

    private Events() {
    }

    public static EventEnvelope userRegistered(UUID eventId, UUID userId, Instant registeredAt) {
        return envelope(eventId, "user.registered.v1", userId.toString(), MAPPER.createObjectNode()
                .put("userId", userId.toString())
                .put("email", "user@example.com")
                .put("registeredAt", registeredAt.toString()));
    }

    public static EventEnvelope tokensConsumed(UUID eventId, UUID userId, long input, long output, Instant consumedAt) {
        return envelope(eventId, "llm.tokens-consumed.v1", userId.toString(), MAPPER.createObjectNode()
                .put("userId", userId.toString())
                .put("conversationId", UUID.randomUUID().toString())
                .put("model", "fable-5")
                .put("provider", "anthropic")
                .put("inputTokens", input)
                .put("outputTokens", output)
                .put("consumedAt", consumedAt.toString()));
    }

    public static EventEnvelope userDeleted(UUID eventId, UUID userId) {
        return envelope(eventId, "user.deleted.v1", userId.toString(), MAPPER.createObjectNode()
                .put("userId", userId.toString())
                .put("requestedAt", Instant.now().toString())
                .put("reason", "GDPR_ERASURE"));
    }

    private static EventEnvelope envelope(UUID eventId, String type, String aggregateId, JsonNode payload) {
        return new EventEnvelope(eventId, type, Instant.now(), aggregateId, payload);
    }
}
