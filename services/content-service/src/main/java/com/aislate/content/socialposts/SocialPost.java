package com.aislate.content.socialposts;

import java.time.Instant;
import java.util.UUID;

import com.aislate.content.shared.ContentStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Short-form social post. The 500-character limit is a domain invariant
 * enforced here (in addition to Bean Validation at the edge), so no code
 * path can persist an oversized post.
 */
@Entity
@Table(name = "social_posts")
public class SocialPost {

    static final int MAX_BODY_LENGTH = 500;

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "body", nullable = false, length = MAX_BODY_LENGTH)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ContentStatus status;

    /** Optimistic locking: concurrent updates lose with a 409 instead of silently overwriting. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected SocialPost() {
        // for JPA
    }

    private SocialPost(UUID userId, String body, Instant now) {
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("Social post body must not be blank");
        }
        if (body.length() > MAX_BODY_LENGTH) {
            throw new IllegalArgumentException(
                    "Social post body must not exceed %d characters".formatted(MAX_BODY_LENGTH));
        }
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.body = body;
        this.status = ContentStatus.DRAFT;
        this.createdAt = now;
    }

    public static SocialPost draft(UUID userId, String body, Instant now) {
        return new SocialPost(userId, body, now);
    }

    public void publish(Instant now) {
        this.status = status.publish();
        this.publishedAt = now;
    }

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public String body() {
        return body;
    }

    public ContentStatus status() {
        return status;
    }

    public long version() {
        return version;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant publishedAt() {
        return publishedAt;
    }
}
