package com.aislate.billing.command.domain;

/** Subscription plan, each with a monthly LLM token allowance. */
public enum Plan {

    FREE(100_000L),
    PRO(2_000_000L);

    private final long monthlyTokenLimit;

    Plan(long monthlyTokenLimit) {
        this.monthlyTokenLimit = monthlyTokenLimit;
    }

    public long monthlyTokenLimit() {
        return monthlyTokenLimit;
    }
}
