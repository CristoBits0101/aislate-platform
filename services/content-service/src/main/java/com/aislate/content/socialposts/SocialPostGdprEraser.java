package com.aislate.content.socialposts;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.content.shared.messaging.UserContentEraser;

/** Plugs the socialposts slice into the shared GDPR erasure handler. */
@Component
class SocialPostGdprEraser implements UserContentEraser {

    private final SocialPostRepository posts;

    SocialPostGdprEraser(SocialPostRepository posts) {
        this.posts = posts;
    }

    @Override
    public long eraseFor(UUID userId) {
        return posts.deleteByUserId(userId);
    }
}
