package com.aislate.content.templates;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;

/** Use case: archive a template (PUBLISHED → ARCHIVED, terminal). */
public final class ArchiveTemplate {

    @Service
    public static class Handler {

        private final TemplateRepository templates;

        public Handler(TemplateRepository templates) {
            this.templates = templates;
        }

        @Transactional
        public TemplateResponse handle(UUID userId, UUID templateId) {
            Template template = templates.findByIdAndUserId(templateId, userId)
                    .orElseThrow(() -> new ContentNotFoundException("Template", templateId));
            template.archive(Instant.now());
            return TemplateResponse.from(templates.save(template));
        }
    }

    private ArchiveTemplate() {
    }
}
