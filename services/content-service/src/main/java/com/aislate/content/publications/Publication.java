package com.aislate.content.publications;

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
 * Long-form publication owned by a user. Lifecycle transitions are delegated
 * to the {@link ContentStatus} state machine.
 */
@Entity
@Table(name = "publications")
public class Publication {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "body", nullable = false, columnDefinition = "text")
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

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected Publication() {
        // for JPA
    }

    private Publication(UUID userId, String title, String body, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.title = title;
        this.body = body;
        this.status = ContentStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Publication draft(UUID userId, String title, String body, Instant now) {
        return new Publication(userId, title, body, now);
    }

    public void publish(Instant now) {
        this.status = status.publish();
        this.publishedAt = now;
        this.updatedAt = now;
    }

    public void archive(Instant now) {
        this.status = status.archive();
        this.updatedAt = now;
    }

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public String title() {
        return title;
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

    public Instant updatedAt() {
        return updatedAt;
    }

    public Instant publishedAt() {
        return publishedAt;
    }
}
