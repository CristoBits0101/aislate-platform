package com.aislate.billing.query.application;

import java.util.UUID;

/** Raised when the queried user has no provisioned quota account. */
public class QuotaAccountNotFoundException extends RuntimeException {

    public QuotaAccountNotFoundException(UUID userId) {
        super("No quota account found for user " + userId);
    }
}
