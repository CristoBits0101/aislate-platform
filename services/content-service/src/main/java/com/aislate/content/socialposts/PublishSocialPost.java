package com.aislate.content.socialposts;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentNotFoundException;
import com.aislate.content.shared.ContentType;
import com.aislate.content.shared.events.ContentEventPublisher;

/**
 * Use case: publish a social post (DRAFT → PUBLISHED), making it visible in
 * the public feed. Status change and {@code content.published.v1} outbox row
 * commit atomically.
 */
public final class PublishSocialPost {

    @Service
    public static class Handler {

        private final SocialPostRepository posts;
        private final ContentEventPublisher events;

        public Handler(SocialPostRepository posts, ContentEventPublisher events) {
            this.posts = posts;
            this.events = events;
        }

        @Transactional
        public SocialPostResponse handle(UUID userId, UUID postId) {
            SocialPost post = posts.findByIdAndUserId(postId, userId)
                    .orElseThrow(() -> new ContentNotFoundException("Social post", postId));

            Instant now = Instant.now();
            post.publish(now);
            SocialPost saved = posts.save(post);

            events.contentPublished(userId, saved.id(), ContentType.SOCIAL_POST, now);
            return SocialPostResponse.from(saved);
        }
    }

    private PublishSocialPost() {
    }
}
