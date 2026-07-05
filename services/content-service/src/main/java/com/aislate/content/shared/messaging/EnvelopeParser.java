package com.aislate.content.shared.messaging;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Translates raw Kafka record values into validated {@link EventEnvelope}s
 * and typed payload records. Centralizing this keeps the Kafka listeners
 * thin and the handlers free of JSON concerns.
 */
@Component
public class EnvelopeParser {

    private final ObjectMapper objectMapper;

    public EnvelopeParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public EventEnvelope parse(String json) {
        EventEnvelope envelope;
        try {
            envelope = objectMapper.readValue(json, EventEnvelope.class);
        } catch (JsonProcessingException e) {
            throw new InvalidEventException("Malformed event envelope", e);
        }
        require(envelope.eventId() != null, "eventId");
        require(envelope.eventType() != null && !envelope.eventType().isBlank(), "eventType");
        require(envelope.occurredAt() != null, "occurredAt");
        require(envelope.aggregateId() != null && !envelope.aggregateId().isBlank(), "aggregateId");
        require(envelope.payload() != null && envelope.payload().isObject(), "payload");
        return envelope;
    }

    public <T> T payload(EventEnvelope envelope, Class<T> type) {
        try {
            return objectMapper.treeToValue(envelope.payload(), type);
        } catch (JsonProcessingException e) {
            throw new InvalidEventException(
                    "Payload of event %s does not match contract %s".formatted(envelope.eventId(), type.getSimpleName()), e);
        }
    }

    private static void require(boolean condition, String field) {
        if (!condition) {
            throw new InvalidEventException("Event envelope violates contract, missing or invalid field: " + field);
        }
    }
}
