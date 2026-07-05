package com.aislate.billing.testsupport;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.aislate.billing.command.idempotency.ProcessedEvent;
import com.aislate.billing.command.idempotency.ProcessedEventRepository;

/** In-memory fake of the idempotency ledger. */
public class InMemoryProcessedEvents implements ProcessedEventRepository {

    private final Map<UUID, ProcessedEvent> byId = new ConcurrentHashMap<>();

    @Override
    public boolean existsById(UUID eventId) {
        return byId.containsKey(eventId);
    }

    @Override
    public ProcessedEvent save(ProcessedEvent event) {
        byId.put(event.eventId(), event);
        return event;
    }

    public int count() {
        return byId.size();
    }
}
