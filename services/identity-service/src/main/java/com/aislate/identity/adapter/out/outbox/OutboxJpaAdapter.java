package com.aislate.identity.adapter.out.outbox;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.aislate.identity.application.port.out.OutboxPort;
import com.aislate.identity.domain.event.DomainEvent;
import com.aislate.identity.domain.event.UserDeleted;
import com.aislate.identity.domain.event.UserRegistered;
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
        if (event instanceof UserRegistered registered) {
            return Map.of(
                    "userId", registered.userId().toString(),
                    "email", registered.email(),
                    "registeredAt", registered.occurredAt().toString());
        }
        if (event instanceof UserDeleted deleted) {
            return Map.of(
                    "userId", deleted.userId().toString(),
                    "requestedAt", deleted.occurredAt().toString(),
                    "reason", deleted.reason().name());
        }
        throw new IllegalArgumentException("Unsupported event type: " + event.eventType());
    }
}
