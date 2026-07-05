package com.aislate.content.socialposts;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.aislate.content.shared.ContentStatus;

/**
 * Repository owned by the socialposts slice.
 *
 * <p>The feed uses <em>keyset pagination</em> over the composite key
 * {@code (created_at, id)}: instead of OFFSET, each page starts strictly
 * after the last row of the previous page. The predicate
 * {@code created_at < ts OR (created_at = ts AND id < lastId)} plus the
 * matching {@code ORDER BY created_at DESC, id DESC} makes every page an
 * index range scan — O(page) instead of O(offset + page) — and pages stay
 * stable when new posts are inserted while a client scrolls (OFFSET would
 * shift rows across page boundaries, duplicating or skipping items).
 */
public interface SocialPostRepository extends Repository<SocialPost, UUID> {

    SocialPost save(SocialPost post);

    Optional<SocialPost> findByIdAndUserId(UUID id, UUID userId);

    long deleteByUserId(UUID userId);

    @Query("""
            select p from SocialPost p
            where p.status = :status
            order by p.createdAt desc, p.id desc
            """)
    List<SocialPost> findFeedPage(@Param("status") ContentStatus status, Pageable pageable);

    @Query("""
            select p from SocialPost p
            where p.status = :status
              and (p.createdAt < :createdAt or (p.createdAt = :createdAt and p.id < :id))
            order by p.createdAt desc, p.id desc
            """)
    List<SocialPost> findFeedPageBefore(
            @Param("status") ContentStatus status,
            @Param("createdAt") Instant createdAt,
            @Param("id") UUID id,
            Pageable pageable);
}
