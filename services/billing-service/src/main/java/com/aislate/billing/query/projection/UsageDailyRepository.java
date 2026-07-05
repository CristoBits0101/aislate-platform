package com.aislate.billing.query.projection;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Narrow contract so the command-side handler can be unit tested with fakes. */
public interface UsageDailyRepository extends Repository<UsageDaily, UsageDailyId> {

    Optional<UsageDaily> findById(UsageDailyId id);

    UsageDaily save(UsageDaily row);

    List<UsageDaily> findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(UUID userId, LocalDate from, LocalDate to);

    void deleteByIdUserId(UUID userId);
}
