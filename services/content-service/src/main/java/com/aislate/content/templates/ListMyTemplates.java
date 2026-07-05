package com.aislate.content.templates;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: list the templates owned by the caller, newest first. */
public final class ListMyTemplates {

    @Service
    public static class Handler {

        private final TemplateRepository templates;

        public Handler(TemplateRepository templates) {
            this.templates = templates;
        }

        @Transactional(readOnly = true)
        public List<TemplateResponse> handle(UUID userId) {
            return templates.findByUserIdOrderByCreatedAtDesc(userId).stream()
                    .map(TemplateResponse::from)
                    .toList();
        }
    }

    private ListMyTemplates() {
    }
}
