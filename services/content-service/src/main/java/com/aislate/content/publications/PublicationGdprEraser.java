package com.aislate.content.publications;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.content.shared.messaging.UserContentEraser;

/** Plugs the publications slice into the shared GDPR erasure handler. */
@Component
class PublicationGdprEraser implements UserContentEraser {

    private final PublicationRepository publications;

    PublicationGdprEraser(PublicationRepository publications) {
        this.publications = publications;
    }

    @Override
    public long eraseFor(UUID userId) {
        return publications.deleteByUserId(userId);
    }
}
