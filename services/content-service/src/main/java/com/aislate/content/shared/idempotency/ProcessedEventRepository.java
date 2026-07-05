package com.aislate.content.shared.idempotency;

import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Narrow contract so the ledger is trivial to fake in unit tests. */
public interface ProcessedEventRepository extends Repository<ProcessedEvent, UUID> {

    boolean existsById(UUID eventId);

    ProcessedEvent save(ProcessedEvent event);
}
