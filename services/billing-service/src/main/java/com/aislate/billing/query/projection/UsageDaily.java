package com.aislate.billing.query.projection;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Read-side projection of {@code llm.tokens-consumed.v1} events, denormalized
 * per user and day so the usage endpoint is a single indexed range scan.
 *
 * <p>It is updated by the command-side event handler in the same transaction
 * as the quota aggregate, which keeps projection and write model consistent
 * without a second consumer or eventual-consistency gap inside this service.
 */
@Entity
@Table(name = "usage_daily")
public class UsageDaily {

    @EmbeddedId
    private UsageDailyId id;

    @Column(name = "input_tokens", nullable = false)
    private long inputTokens;

    @Column(name = "output_tokens", nullable = false)
    private long outputTokens;

    @Column(name = "requests", nullable = false)
    private long requests;

    protected UsageDaily() {
        // for JPA
    }

    private UsageDaily(UsageDailyId id) {
        this.id = id;
    }

    public static UsageDaily emptyFor(UUID userId, LocalDate day) {
        return new UsageDaily(new UsageDailyId(userId, day));
    }

    /** Accumulates one consumption event into the daily bucket. */
    public void record(long input, long output) {
        this.inputTokens += input;
        this.outputTokens += output;
        this.requests++;
    }

    public UsageDailyId id() {
        return id;
    }

    public long inputTokens() {
        return inputTokens;
    }

    public long outputTokens() {
        return outputTokens;
    }

    public long requests() {
        return requests;
    }
}
