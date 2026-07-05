package com.aislate.billing.command.idempotency;

import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Narrow contract, see {@link com.aislate.billing.command.persistence.QuotaAccountRepository}. */
public interface ProcessedEventRepository extends Repository<ProcessedEvent, UUID> {

    boolean existsById(UUID eventId);

    ProcessedEvent save(ProcessedEvent event);
}
