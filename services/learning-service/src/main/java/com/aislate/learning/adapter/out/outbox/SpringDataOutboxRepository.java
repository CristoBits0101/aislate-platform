package com.aislate.learning.adapter.out.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for {@link OutboxMessageJpaEntity}. */
public interface SpringDataOutboxRepository extends JpaRepository<OutboxMessageJpaEntity, UUID> {

    /** Oldest unpublished messages first, capped to keep each tick bounded. */
    List<OutboxMessageJpaEntity> findTop100ByPublishedAtIsNullOrderByOccurredAtAsc();
}
