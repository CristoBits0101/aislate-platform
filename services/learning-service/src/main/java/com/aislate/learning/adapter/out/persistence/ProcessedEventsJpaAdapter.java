package com.aislate.learning.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.learning.application.port.out.ProcessedEventsPort;

/**
 * Idempotency ledger adapter. Runs inside the consumer's transaction, so
 * "check and record" commits atomically with the effect of the event; the
 * primary key on {@code event_id} is the last line of defense against races.
 */
@Component
public class ProcessedEventsJpaAdapter implements ProcessedEventsPort {

    private final SpringDataProcessedEventRepository repository;

    public ProcessedEventsJpaAdapter(SpringDataProcessedEventRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean markIfNotProcessed(UUID eventId, String eventType, Instant processedAt) {
        if (repository.existsById(eventId)) {
            return false;
        }
        repository.save(new ProcessedEventJpaEntity(eventId, eventType, processedAt));
        return true;
    }
}
