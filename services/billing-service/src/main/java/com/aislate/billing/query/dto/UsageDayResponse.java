package com.aislate.billing.query.dto;

import java.time.LocalDate;

/** One point of the daily usage series. */
public record UsageDayResponse(
        LocalDate day,
        long inputTokens,
        long outputTokens,
        long totalTokens,
        long requests) {
}
