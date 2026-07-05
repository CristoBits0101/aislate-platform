package com.aislate.learning.adapter.out.outbox;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.aislate.learning.application.port.out.OutboxPort;
import com.aislate.learning.domain.event.CardReviewed;
import com.aislate.learning.domain.event.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Outbox adapter that serializes domain events into the platform envelope
 * ({@code contracts/events/envelope.schema.json}) and stores them in the
 * {@code outbox} table within the caller's transaction.
 */
@Component
public class OutboxJpaAdapter implements OutboxPort {

    private final SpringDataOutboxRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxJpaAdapter(SpringDataOutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void append(DomainEvent event) {
        repository.save(new OutboxMessageJpaEntity(
                event.eventId(),
                event.aggregateId(),
                event.eventType(),
                serializeEnvelope(event),
                event.occurredAt()));
    }

    private String serializeEnvelope(DomainEvent event) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", event.eventId().toString());
        envelope.put("eventType", event.eventType());
        envelope.put("occurredAt", event.occurredAt().toString());
        envelope.put("aggregateId", event.aggregateId());
        envelope.put("payload", payloadOf(event));
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize event " + event.eventId(), e);
        }
    }

    /** Maps each event type to its versioned payload contract. */
    private Map<String, Object> payloadOf(DomainEvent event) {
        if (event instanceof CardReviewed reviewed) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("userId", reviewed.userId().toString());
            payload.put("deckId", reviewed.deckId().toString());
            payload.put("cardId", reviewed.cardId().toString());
            payload.put("quality", reviewed.quality());
            payload.put("nextDueAt", reviewed.nextDueAt().toString());
            payload.put("reviewedAt", reviewed.reviewedAt().toString());
            return payload;
        }
        throw new IllegalArgumentException("Unsupported event type: " + event.eventType());
    }
}
