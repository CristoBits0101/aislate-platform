package com.aislate.content.shared.outbox;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Transactional Outbox row. Domain events are stored in the same database
 * transaction as the state change that produced them (e.g. flipping a
 * template to PUBLISHED); a scheduled relay publishes them to Kafka
 * afterwards. This guarantees no event is lost and no event is published for
 * a rolled-back transaction.
 *
 * <p>The row id doubles as the envelope {@code eventId}, so relay retries
 * republish with the same id and downstream idempotent consumers dedupe.
 */
@Entity
@Table(name = "outbox")
public class OutboxEvent {

    @Id
    private UUID id;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "aggregate_id", nullable = false, length = 64)
    private String aggregateId;

    @Column(name = "payload", nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected OutboxEvent() {
        // for JPA
    }

    private OutboxEvent(String eventType, String aggregateId, String payload) {
        this.id = UUID.randomUUID();
        this.eventType = eventType;
        this.aggregateId = aggregateId;
        this.payload = payload;
        this.createdAt = Instant.now();
    }

    public static OutboxEvent of(String eventType, String aggregateId, String payload) {
        return new OutboxEvent(eventType, aggregateId, payload);
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
    }

    public UUID id() {
        return id;
    }

    public String eventType() {
        return eventType;
    }

    public String aggregateId() {
        return aggregateId;
    }

    public String payload() {
        return payload;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant publishedAt() {
        return publishedAt;
    }
}
