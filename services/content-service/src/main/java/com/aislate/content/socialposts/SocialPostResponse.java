package com.aislate.content.socialposts;

import java.time.Instant;
import java.util.UUID;

import com.aislate.content.shared.ContentStatus;

/** Read model of a social post as exposed over HTTP. */
public record SocialPostResponse(
        UUID id,
        UUID userId,
        String body,
        ContentStatus status,
        Instant createdAt,
        Instant publishedAt) {

    public static SocialPostResponse from(SocialPost post) {
        return new SocialPostResponse(
                post.id(),
                post.userId(),
                post.body(),
                post.status(),
                post.createdAt(),
                post.publishedAt());
    }
}
