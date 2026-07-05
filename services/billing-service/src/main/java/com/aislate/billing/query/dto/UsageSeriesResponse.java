package com.aislate.billing.query.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Read model returned by {@code GET /api/billing/usage/{userId}}. */
public record UsageSeriesResponse(
        UUID userId,
        LocalDate from,
        LocalDate to,
        List<UsageDayResponse> days) {
}
