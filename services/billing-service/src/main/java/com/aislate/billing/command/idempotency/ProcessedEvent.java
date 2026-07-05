package com.aislate.billing.command.idempotency;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Idempotent Consumer ledger. Kafka gives at-least-once delivery, so each
 * consumed eventId is recorded in the same transaction as its side effects.
 * A redelivered event finds its id here and is skipped; a concurrent
 * duplicate hits the primary key constraint and rolls back.
 */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedEvent() {
        // for JPA
    }

    public ProcessedEvent(UUID eventId, Instant processedAt) {
        this.eventId = eventId;
        this.processedAt = processedAt;
    }

    public UUID eventId() {
        return eventId;
    }

    public Instant processedAt() {
        return processedAt;
    }
}
