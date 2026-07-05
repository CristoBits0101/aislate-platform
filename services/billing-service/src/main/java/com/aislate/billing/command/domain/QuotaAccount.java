package com.aislate.billing.command.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;

/**
 * Write-side aggregate tracking a user's monthly token quota.
 *
 * <p>Concurrency: multiple {@code llm.tokens-consumed.v1} events for the same
 * user may be processed concurrently (different partitions or rebalances), so
 * the aggregate carries a {@link Version} column for optimistic locking. The
 * event handler retries on conflict.
 *
 * <p>Window: quotas renew on calendar months (UTC). The first consumption or
 * provisioning event of a new month resets the window.
 */
@Entity
@Table(name = "quota_accounts")
public class QuotaAccount {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan", nullable = false, length = 16)
    private Plan plan;

    @Column(name = "monthly_token_limit", nullable = false)
    private long monthlyTokenLimit;

    @Column(name = "consumed_tokens", nullable = false)
    private long consumedTokens;

    @Column(name = "window_start", nullable = false)
    private LocalDate windowStart;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient
    private final List<QuotaExceeded> domainEvents = new ArrayList<>();

    protected QuotaAccount() {
        // for JPA
    }

    private QuotaAccount(UUID userId, Plan plan, LocalDate onDay) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.plan = plan;
        this.monthlyTokenLimit = plan.monthlyTokenLimit();
        this.consumedTokens = 0L;
        this.windowStart = onDay.withDayOfMonth(1);
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    /** Provisions a fresh account whose first window is the month of {@code onDay}. */
    public static QuotaAccount provision(UUID userId, Plan plan, LocalDate onDay) {
        return new QuotaAccount(userId, plan, onDay);
    }

    /**
     * Applies token consumption that happened on {@code onDay}.
     *
     * <p>Raises a single {@link QuotaExceeded} domain event the moment the
     * running total crosses the monthly limit. Further consumption within the
     * same window keeps counting but does not raise duplicate events.
     */
    public void consume(long tokens, LocalDate onDay) {
        if (tokens < 0) {
            throw new IllegalArgumentException("tokens must be >= 0, got " + tokens);
        }
        renewWindowIfNeeded(onDay);
        boolean wasWithinLimit = consumedTokens <= monthlyTokenLimit;
        consumedTokens += tokens;
        updatedAt = Instant.now();
        if (wasWithinLimit && consumedTokens > monthlyTokenLimit) {
            domainEvents.add(new QuotaExceeded(
                    userId, QuotaExceeded.MONTHLY_TOKENS, monthlyTokenLimit, consumedTokens, windowEndsAt()));
        }
    }

    private void renewWindowIfNeeded(LocalDate onDay) {
        if (!onDay.isBefore(windowStart.plusMonths(1))) {
            windowStart = onDay.withDayOfMonth(1);
            consumedTokens = 0L;
        }
    }

    /** Exclusive end of the current window as an instant (UTC midnight). */
    public Instant windowEndsAt() {
        return windowStart.plusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    /** Returns and clears the events recorded since the last pull. */
    public List<QuotaExceeded> pullDomainEvents() {
        List<QuotaExceeded> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public Plan plan() {
        return plan;
    }

    public long monthlyTokenLimit() {
        return monthlyTokenLimit;
    }

    public long consumedTokens() {
        return consumedTokens;
    }

    public long remainingTokens() {
        return Math.max(0L, monthlyTokenLimit - consumedTokens);
    }

    public boolean isExceeded() {
        return consumedTokens > monthlyTokenLimit;
    }

    public LocalDate windowStart() {
        return windowStart;
    }
}
