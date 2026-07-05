package com.aislate.content.publications;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: create a publication as a DRAFT. */
public final class CreatePublication {

    public record Command(UUID userId, String title, String body) {
    }

    @Service
    public static class Handler {

        private final PublicationRepository publications;

        public Handler(PublicationRepository publications) {
            this.publications = publications;
        }

        @Transactional
        public PublicationResponse handle(Command command) {
            Publication publication =
                    Publication.draft(command.userId(), command.title(), command.body(), Instant.now());
            return PublicationResponse.from(publications.save(publication));
        }
    }

    private CreatePublication() {
    }
}
