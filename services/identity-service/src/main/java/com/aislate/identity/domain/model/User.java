package com.aislate.identity.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.aislate.identity.domain.event.DomainEvent;
import com.aislate.identity.domain.event.UserDeleted;
import com.aislate.identity.domain.event.UserRegistered;
import com.aislate.identity.domain.exception.UserAlreadyDeletedException;

/**
 * The {@code User} aggregate root.
 *
 * <p>Pure domain object with no framework dependencies. State transitions go
 * through intention-revealing methods that enforce invariants and record
 * {@link DomainEvent}s. Events are collected on the aggregate and pulled by
 * the application layer, which forwards them to the transactional outbox
 * within the same database transaction.</p>
 */
public final class User {

    /** Default role granted to every self-registered account. */
    public static final String DEFAULT_ROLE = "USER";

    private final UserId id;
    private final EmailAddress email;
    private final Instant registeredAt;
    private final Set<String> roles;

    private HashedPassword password;
    private UserStatus status;

    private final List<DomainEvent> domainEvents = new ArrayList<>();

    private User(
            UserId id,
            EmailAddress email,
            HashedPassword password,
            UserStatus status,
            Set<String> roles,
            Instant registeredAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.password = Objects.requireNonNull(password, "password must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.roles = Set.copyOf(Objects.requireNonNull(roles, "roles must not be null"));
        this.registeredAt = Objects.requireNonNull(registeredAt, "registeredAt must not be null");
        if (this.roles.isEmpty()) {
            throw new IllegalArgumentException("a user must have at least one role");
        }
    }

    /**
     * Factory for registering a brand new user.
     *
     * <p>The aggregate is created {@link UserStatus#ACTIVE} with the default
     * role and a {@link UserRegistered} event is recorded.</p>
     *
     * @param id       identity of the new aggregate
     * @param email    validated email address
     * @param password already-hashed credential
     * @param now      registration instant supplied by the caller's clock
     * @return the newly registered aggregate
     */
    public static User register(UserId id, EmailAddress email, HashedPassword password, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        User user = new User(id, email, password, UserStatus.ACTIVE, Set.of(DEFAULT_ROLE), now);
        user.domainEvents.add(UserRegistered.of(id, email, now));
        return user;
    }

    /**
     * Rebuilds an aggregate from persisted state without recording events.
     */
    public static User reconstitute(
            UserId id,
            EmailAddress email,
            HashedPassword password,
            UserStatus status,
            Set<String> roles,
            Instant registeredAt) {
        return new User(id, email, password, status, roles, registeredAt);
    }

    /**
     * Marks the account for deletion and records a {@link UserDeleted} event.
     *
     * @throws UserAlreadyDeletedException when deletion was already requested
     */
    public void markForDeletion(DeletionReason reason, Instant now) {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(now, "now must not be null");
        if (status == UserStatus.PENDING_DELETION) {
            throw new UserAlreadyDeletedException(id);
        }
        status = UserStatus.PENDING_DELETION;
        domainEvents.add(UserDeleted.of(id, reason, now));
    }

    /** Blocks the account without deleting it. */
    public void disable() {
        if (status == UserStatus.ACTIVE) {
            status = UserStatus.DISABLED;
        }
    }

    /** Replaces the stored credential hash. */
    public void changePassword(HashedPassword newPassword) {
        this.password = Objects.requireNonNull(newPassword, "newPassword must not be null");
    }

    /** Whether the account is allowed to authenticate. */
    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    /**
     * Returns the recorded events and clears the internal buffer so the same
     * event is never dispatched twice.
     */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }

    public UserId id() {
        return id;
    }

    public EmailAddress email() {
        return email;
    }

    public HashedPassword password() {
        return password;
    }

    public UserStatus status() {
        return status;
    }

    public Set<String> roles() {
        return roles;
    }

    public Instant registeredAt() {
        return registeredAt;
    }
}
