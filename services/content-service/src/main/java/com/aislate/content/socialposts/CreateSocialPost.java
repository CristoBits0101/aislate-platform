package com.aislate.content.socialposts;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: create a social post as a DRAFT (max 500 characters, domain invariant). */
public final class CreateSocialPost {

    public record Command(UUID userId, String body) {
    }

    @Service
    public static class Handler {

        private final SocialPostRepository posts;

        public Handler(SocialPostRepository posts) {
            this.posts = posts;
        }

        @Transactional
        public SocialPostResponse handle(Command command) {
            SocialPost post = SocialPost.draft(command.userId(), command.body(), Instant.now());
            return SocialPostResponse.from(posts.save(post));
        }
    }

    private CreateSocialPost() {
    }
}
