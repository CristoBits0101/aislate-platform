package com.aislate.content.templates;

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
 * Reusable content template owned by a user. Lifecycle transitions are
 * delegated to the {@link ContentStatus} state machine, so illegal moves
 * (publishing twice, editing published content, archiving a draft) are
 * rejected in one place.
 */
@Entity
@Table(name = "templates")
public class Template {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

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

    protected Template() {
        // for JPA
    }

    private Template(UUID userId, String name, String body, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.name = name;
        this.body = body;
        this.status = ContentStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Template draft(UUID userId, String name, String body, Instant now) {
        return new Template(userId, name, body, now);
    }

    /** Only drafts are editable; enforced by the state machine. */
    public void update(String name, String body, Instant now) {
        status.requireEditable();
        this.name = name;
        this.body = body;
        this.updatedAt = now;
    }

    public void publish(Instant now) {
        this.status = status.publish();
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

    public String name() {
        return name;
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
}
