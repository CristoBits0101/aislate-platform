package com.aislate.learning.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repository for {@link DeckJpaEntity}. */
public interface SpringDataDeckRepository extends JpaRepository<DeckJpaEntity, UUID> {

    Optional<DeckJpaEntity> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query("delete from DeckJpaEntity d where d.userId = :userId")
    void deleteAllByUserIdInBulk(@Param("userId") UUID userId);
}
