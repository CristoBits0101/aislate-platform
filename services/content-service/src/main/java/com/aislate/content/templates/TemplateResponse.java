package com.aislate.content.templates;

import java.time.Instant;
import java.util.UUID;

import com.aislate.content.shared.ContentStatus;

/** Read model of a template as exposed over HTTP. */
public record TemplateResponse(
        UUID id,
        String name,
        String body,
        ContentStatus status,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public static TemplateResponse from(Template template) {
        return new TemplateResponse(
                template.id(),
                template.name(),
                template.body(),
                template.status(),
                template.version(),
                template.createdAt(),
                template.updatedAt());
    }
}
