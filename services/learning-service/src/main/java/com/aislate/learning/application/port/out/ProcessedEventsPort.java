package com.aislate.learning.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbound port: consumer-side idempotency ledger.
 *
 * <p>Kafka delivers at-least-once, so every consumed event id is recorded
 * and redeliveries are recognized and skipped.</p>
 */
public interface ProcessedEventsPort {

    /**
     * Records the event as processed.
     *
     * @return {@code true} if this is the first time the event is seen,
     *         {@code false} if it was already processed (redelivery)
     */
    boolean markIfNotProcessed(UUID eventId, String eventType, Instant processedAt);
}
