package com.aislate.content.templates;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;

/**
 * Use case: edit a template. The state machine only allows this on DRAFT;
 * editing PUBLISHED or ARCHIVED content yields 409.
 */
public final class UpdateTemplate {

    public record Command(UUID userId, UUID templateId, String name, String body) {
    }

    @Service
    public static class Handler {

        private final TemplateRepository templates;

        public Handler(TemplateRepository templates) {
            this.templates = templates;
        }

        @Transactional
        public TemplateResponse handle(Command command) {
            Template template = templates.findByIdAndUserId(command.templateId(), command.userId())
                    .orElseThrow(() -> new ContentNotFoundException("Template", command.templateId()));
            template.update(command.name(), command.body(), Instant.now());
            return TemplateResponse.from(templates.save(template));
        }
    }

    private UpdateTemplate() {
    }
}
