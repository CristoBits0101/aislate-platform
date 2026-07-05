package com.aislate.billing.query.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.aislate.billing.command.domain.Plan;

/** Read model returned by {@code GET /api/billing/quota/{userId}}. */
public record QuotaStatusResponse(
        UUID userId,
        Plan plan,
        long monthlyTokenLimit,
        long consumedTokens,
        long remainingTokens,
        boolean exceeded,
        LocalDate windowStart,
        Instant windowEndsAt) {
}
