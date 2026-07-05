package com.aislate.content.publications;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/**
 * Repository owned by the publications slice. All lookups are scoped by
 * {@code userId} so ownership is enforced by the query itself (404 for
 * somebody else's content, never 403).
 */
public interface PublicationRepository extends Repository<Publication, UUID> {

    Publication save(Publication publication);

    Optional<Publication> findByIdAndUserId(UUID id, UUID userId);

    long deleteByUserId(UUID userId);
}
