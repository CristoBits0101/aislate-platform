package com.aislate.identity.domain.model;

/** Lifecycle states of a {@link User} aggregate. */
public enum UserStatus {

    /** The user can authenticate and use the platform. */
    ACTIVE,

    /** The user is blocked and cannot authenticate. */
    DISABLED,

    /** Deletion was requested and downstream erasure is in progress. */
    PENDING_DELETION
}
