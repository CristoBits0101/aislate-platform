package com.aislate.content.publications;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;

/**
 * Use case: fetch one publication. Reads are owner-scoped like writes, so
 * drafts are never exposed to other users and existence is not leaked.
 */
public final class GetPublication {

    @Service
    public static class Handler {

        private final PublicationRepository publications;

        public Handler(PublicationRepository publications) {
            this.publications = publications;
        }

        @Transactional(readOnly = true)
        public PublicationResponse handle(UUID userId, UUID publicationId) {
            return publications.findByIdAndUserId(publicationId, userId)
                    .map(PublicationResponse::from)
                    .orElseThrow(() -> new ContentNotFoundException("Publication", publicationId));
        }
    }

    private GetPublication() {
    }
}
