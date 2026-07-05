package com.aislate.content.shared.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/**
 * Narrow, intention-revealing contract (only the operations the service
 * actually needs), which also keeps it trivial to fake in unit tests.
 */
public interface OutboxRepository extends Repository<OutboxEvent, UUID> {

    OutboxEvent save(OutboxEvent event);

    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}
