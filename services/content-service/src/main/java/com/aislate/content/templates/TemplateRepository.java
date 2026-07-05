package com.aislate.content.templates;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/**
 * Repository owned by the templates slice. Lookups are always scoped by
 * {@code userId}, so ownership is enforced by the query itself: content that
 * exists but belongs to somebody else is indistinguishable from content that
 * does not exist (404, never 403).
 */
public interface TemplateRepository extends Repository<Template, UUID> {

    Template save(Template template);

    Optional<Template> findByIdAndUserId(UUID id, UUID userId);

    List<Template> findByUserIdOrderByCreatedAtDesc(UUID userId);

    long deleteByUserId(UUID userId);
}
