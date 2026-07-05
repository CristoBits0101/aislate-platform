package com.aislate.billing.query.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.billing.command.domain.QuotaAccount;
import com.aislate.billing.command.persistence.QuotaAccountRepository;
import com.aislate.billing.query.dto.QuotaStatusResponse;
import com.aislate.billing.query.dto.UsageDayResponse;
import com.aislate.billing.query.dto.UsageSeriesResponse;
import com.aislate.billing.query.projection.UsageDaily;
import com.aislate.billing.query.projection.UsageDailyRepository;

/**
 * Read-side use cases.
 *
 * <p>Usage queries hit the {@code usage_daily} projection. Quota status reads
 * the write table directly: it is a single-row lookup by unique key, so a
 * dedicated projection would add replication lag for zero query-cost benefit.
 * CQRS here means separate models where reads need a different shape, not a
 * dogmatic copy of every table.
 */
@Service
public class BillingQueryService {

    private static final int DEFAULT_RANGE_DAYS = 30;
    private static final int MAX_RANGE_DAYS = 366;

    private final QuotaAccountRepository quotaAccounts;
    private final UsageDailyRepository usageDaily;
    private final Clock clock;

    public BillingQueryService(QuotaAccountRepository quotaAccounts, UsageDailyRepository usageDaily, Clock clock) {
        this.quotaAccounts = quotaAccounts;
        this.usageDaily = usageDaily;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public QuotaStatusResponse quotaFor(UUID userId) {
        QuotaAccount account = quotaAccounts.findByUserId(userId)
                .orElseThrow(() -> new QuotaAccountNotFoundException(userId));
        return new QuotaStatusResponse(
                account.userId(),
                account.plan(),
                account.monthlyTokenLimit(),
                account.consumedTokens(),
                account.remainingTokens(),
                account.isExceeded(),
                account.windowStart(),
                account.windowEndsAt());
    }

    @Transactional(readOnly = true)
    public UsageSeriesResponse usageFor(UUID userId, LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to != null ? to : LocalDate.now(clock);
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(DEFAULT_RANGE_DAYS);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        if (effectiveFrom.plusDays(MAX_RANGE_DAYS).isBefore(effectiveTo)) {
            throw new IllegalArgumentException("Range must not exceed " + MAX_RANGE_DAYS + " days");
        }
        List<UsageDayResponse> days = usageDaily
                .findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(userId, effectiveFrom, effectiveTo)
                .stream()
                .map(BillingQueryService::toDto)
                .toList();
        return new UsageSeriesResponse(userId, effectiveFrom, effectiveTo, days);
    }

    private static UsageDayResponse toDto(UsageDaily row) {
        return new UsageDayResponse(
                row.id().day(),
                row.inputTokens(),
                row.outputTokens(),
                row.inputTokens() + row.outputTokens(),
                row.requests());
    }
}
