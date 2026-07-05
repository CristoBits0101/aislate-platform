package com.aislate.content.templates;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: create a template as a DRAFT. One file per use case is the unit
 * of change in Vertical Slice Architecture: command, handler and nothing
 * else.
 */
public final class CreateTemplate {

    public record Command(UUID userId, String name, String body) {
    }

    @Service
    public static class Handler {

        private final TemplateRepository templates;

        public Handler(TemplateRepository templates) {
            this.templates = templates;
        }

        @Transactional
        public TemplateResponse handle(Command command) {
            Template template = Template.draft(command.userId(), command.name(), command.body(), Instant.now());
            return TemplateResponse.from(templates.save(template));
        }
    }

    private CreateTemplate() {
    }
}
