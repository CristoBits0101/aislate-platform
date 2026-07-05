package com.aislate.content.publications;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;
import com.aislate.content.shared.ContentType;
import com.aislate.content.shared.events.ContentEventPublisher;

/**
 * Use case: publish a publication (DRAFT → PUBLISHED). Status change and
 * {@code content.published.v1} outbox row commit atomically.
 */
public final class PublishPublication {

    @Service
    public static class Handler {

        private final PublicationRepository publications;
        private final ContentEventPublisher events;

        public Handler(PublicationRepository publications, ContentEventPublisher events) {
            this.publications = publications;
            this.events = events;
        }

        @Transactional
        public PublicationResponse handle(UUID userId, UUID publicationId) {
            Publication publication = publications.findByIdAndUserId(publicationId, userId)
                    .orElseThrow(() -> new ContentNotFoundException("Publication", publicationId));

            Instant now = Instant.now();
            publication.publish(now);
            Publication saved = publications.save(publication);

            events.contentPublished(userId, saved.id(), ContentType.PUBLICATION, now);
            return PublicationResponse.from(saved);
        }
    }

    private PublishPublication() {
    }
}
