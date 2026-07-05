package com.aislate.billing.query.api;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.aislate.billing.query.application.BillingQueryService;
import com.aislate.billing.query.dto.QuotaStatusResponse;
import com.aislate.billing.query.dto.UsageSeriesResponse;

/**
 * Read-side REST API. There are intentionally no write endpoints: the write
 * side is driven exclusively by Kafka events.
 *
 * <p>AuthN/AuthZ is enforced at the gateway; this service is not exposed
 * outside the private network.
 */
@RestController
@RequestMapping("/api/billing")
public class BillingQueryController {

    private final BillingQueryService queryService;

    public BillingQueryController(BillingQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/quota/{userId}")
    public QuotaStatusResponse quota(@PathVariable UUID userId) {
        return queryService.quotaFor(userId);
    }

    @GetMapping("/usage/{userId}")
    public UsageSeriesResponse usage(
            @PathVariable UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return queryService.usageFor(userId, from, to);
    }
}
