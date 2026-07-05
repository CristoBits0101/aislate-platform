package com.aislate.billing.testsupport;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.aislate.billing.query.projection.UsageDaily;
import com.aislate.billing.query.projection.UsageDailyId;
import com.aislate.billing.query.projection.UsageDailyRepository;

/** In-memory fake of the daily usage projection. */
public class InMemoryUsageDaily implements UsageDailyRepository {

    private final Map<UsageDailyId, UsageDaily> byId = new ConcurrentHashMap<>();

    @Override
    public Optional<UsageDaily> findById(UsageDailyId id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public UsageDaily save(UsageDaily row) {
        byId.put(row.id(), row);
        return row;
    }

    @Override
    public List<UsageDaily> findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(UUID userId, LocalDate from, LocalDate to) {
        return byId.values().stream()
                .filter(row -> row.id().userId().equals(userId))
                .filter(row -> !row.id().day().isBefore(from) && !row.id().day().isAfter(to))
                .sorted(Comparator.comparing(row -> row.id().day()))
                .toList();
    }

    @Override
    public void deleteByIdUserId(UUID userId) {
        byId.keySet().removeIf(id -> id.userId().equals(userId));
    }

    public int count() {
        return byId.size();
    }
}
