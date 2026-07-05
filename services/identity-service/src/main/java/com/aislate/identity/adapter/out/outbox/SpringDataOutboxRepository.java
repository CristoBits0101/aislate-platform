package com.aislate.identity.adapter.out.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for {@link OutboxMessageJpaEntity}. */
public interface SpringDataOutboxRepository extends JpaRepository<OutboxMessageJpaEntity, UUID> {

    /** Oldest pending messages first so relative event order is preserved. */
    List<OutboxMessageJpaEntity> findTop100ByPublishedAtIsNullOrderByOccurredAtAsc();
}
