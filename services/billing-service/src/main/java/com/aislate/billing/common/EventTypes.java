package com.aislate.billing.common;

/** Event type identifiers, as defined in {@code contracts/events}. */
public final class EventTypes {

    public static final String USER_REGISTERED = "user.registered.v1";
    public static final String USER_DELETED = "user.deleted.v1";
    public static final String TOKENS_CONSUMED = "llm.tokens-consumed.v1";
    public static final String QUOTA_EXCEEDED = "llm.quota-exceeded.v1";

    private EventTypes() {
    }
}
