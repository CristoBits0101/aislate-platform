package com.aislate.learning.application.fake;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.aislate.learning.application.port.out.ProcessedEventsPort;

/** In-memory idempotency ledger for application-layer tests. */
public class InMemoryProcessedEvents implements ProcessedEventsPort {

    private final Set<UUID> seen = new HashSet<>();

    @Override
    public boolean markIfNotProcessed(UUID eventId, String eventType, Instant processedAt) {
        return seen.add(eventId);
    }
}
