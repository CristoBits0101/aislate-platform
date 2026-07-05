package com.aislate.content.templates;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.content.shared.messaging.UserContentEraser;

/** Plugs the templates slice into the shared GDPR erasure handler. */
@Component
class TemplateGdprEraser implements UserContentEraser {

    private final TemplateRepository templates;

    TemplateGdprEraser(TemplateRepository templates) {
        this.templates = templates;
    }

    @Override
    public long eraseFor(UUID userId) {
        return templates.deleteByUserId(userId);
    }
}
