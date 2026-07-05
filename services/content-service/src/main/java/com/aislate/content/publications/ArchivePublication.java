package com.aislate.content.publications;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;

/** Use case: archive a publication (PUBLISHED → ARCHIVED, terminal). */
public final class ArchivePublication {

    @Service
    public static class Handler {

        private final PublicationRepository publications;

        public Handler(PublicationRepository publications) {
            this.publications = publications;
        }

        @Transactional
        public PublicationResponse handle(UUID userId, UUID publicationId) {
            Publication publication = publications.findByIdAndUserId(publicationId, userId)
                    .orElseThrow(() -> new ContentNotFoundException("Publication", publicationId));
            publication.archive(Instant.now());
            return PublicationResponse.from(publications.save(publication));
        }
    }

    private ArchivePublication() {
    }
}
