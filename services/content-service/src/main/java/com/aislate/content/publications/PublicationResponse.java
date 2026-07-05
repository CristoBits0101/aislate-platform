package com.aislate.content.publications;

import java.time.Instant;
import java.util.UUID;

import com.aislate.content.shared.ContentStatus;

/** Read model of a publication as exposed over HTTP. */
public record PublicationResponse(
        UUID id,
        String title,
        String body,
        ContentStatus status,
        long version,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt) {

    public static PublicationResponse from(Publication publication) {
        return new PublicationResponse(
                publication.id(),
                publication.title(),
                publication.body(),
                publication.status(),
                publication.version(),
                publication.createdAt(),
                publication.updatedAt(),
                publication.publishedAt());
    }
}
