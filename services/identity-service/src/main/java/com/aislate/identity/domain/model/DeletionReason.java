package com.aislate.identity.domain.model;

/**
 * Reason a user account was requested to be deleted.
 *
 * <p>Values mirror the {@code user.deleted.v1} event contract.</p>
 */
public enum DeletionReason {
    USER_REQUEST,
    GDPR_ERASURE,
    ADMIN_ACTION
}
