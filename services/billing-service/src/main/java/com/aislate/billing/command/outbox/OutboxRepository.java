package com.aislate.billing.command.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Narrow contract, see {@link com.aislate.billing.command.persistence.QuotaAccountRepository}. */
public interface OutboxRepository extends Repository<OutboxEvent, UUID> {

    OutboxEvent save(OutboxEvent event);

    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}
