package com.aislate.content.templates;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;
import com.aislate.content.shared.ContentType;
import com.aislate.content.shared.events.ContentEventPublisher;

/**
 * Use case: publish a template (DRAFT → PUBLISHED). The status change and
 * the {@code content.published.v1} outbox row commit in the same
 * transaction, so the event is emitted exactly when the publish is durable.
 */
public final class PublishTemplate {

    @Service
    public static class Handler {

        private final TemplateRepository templates;
        private final ContentEventPublisher events;

        public Handler(TemplateRepository templates, ContentEventPublisher events) {
            this.templates = templates;
            this.events = events;
        }

        @Transactional
        public TemplateResponse handle(UUID userId, UUID templateId) {
            Template template = templates.findByIdAndUserId(templateId, userId)
                    .orElseThrow(() -> new ContentNotFoundException("Template", templateId));

            Instant now = Instant.now();
            template.publish(now);
            Template saved = templates.save(template);

            events.contentPublished(userId, saved.id(), ContentType.TEMPLATE, now);
            return TemplateResponse.from(saved);
        }
    }

    private PublishTemplate() {
    }
}
