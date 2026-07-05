package com.aislate.learning.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repository for {@link CardJpaEntity}. */
public interface SpringDataCardRepository extends JpaRepository<CardJpaEntity, UUID> {

    /**
     * The study queue: due cards ordered by urgency. Served by the
     * {@code (user_id, due_at)} composite index, which acts as a persistent
     * priority queue — the range scan returns rows already sorted, no
     * in-memory sort needed.
     */
    List<CardJpaEntity> findByDeckIdAndUserIdAndDueAtLessThanEqualOrderByDueAtAsc(
            UUID deckId, UUID userId, Instant dueAt);

    @Modifying
    @Query("delete from CardJpaEntity c where c.userId = :userId")
    void deleteAllByUserIdInBulk(@Param("userId") UUID userId);
}
