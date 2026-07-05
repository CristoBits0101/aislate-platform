package com.aislate.billing.query.projection;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

/**
 * Persistence test of the read-side projection against H2 (PostgreSQL mode),
 * with the schema created by the production Flyway migration. No Docker.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class UsageDailyProjectionTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 7, 4);

    @Autowired
    private UsageDailyRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("persists and accumulates a daily bucket")
    void persistsAndAccumulates() {
        UsageDaily row = UsageDaily.emptyFor(USER_ID, DAY);
        row.record(100, 200);
        repository.save(row);
        entityManager.flush();
        entityManager.clear();

        UsageDaily reloaded = repository.findById(new UsageDailyId(USER_ID, DAY)).orElseThrow();
        reloaded.record(10, 20);
        repository.save(reloaded);
        entityManager.flush();
        entityManager.clear();

        UsageDaily result = repository.findById(new UsageDailyId(USER_ID, DAY)).orElseThrow();
        assertThat(result.inputTokens()).isEqualTo(110);
        assertThat(result.outputTokens()).isEqualTo(220);
        assertThat(result.requests()).isEqualTo(2);
    }

    @Test
    @DisplayName("range query returns only the requested user and window, ordered by day")
    void rangeQueryIsFilteredAndOrdered() {
        UUID otherUser = UUID.randomUUID();
        persistRow(USER_ID, DAY.plusDays(2), 3);
        persistRow(USER_ID, DAY, 1);
        persistRow(USER_ID, DAY.plusDays(1), 2);
        persistRow(USER_ID, DAY.plusDays(10), 99);
        persistRow(otherUser, DAY, 77);
        entityManager.flush();
        entityManager.clear();

        List<UsageDaily> series = repository
                .findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(USER_ID, DAY, DAY.plusDays(2));

        assertThat(series).hasSize(3);
        assertThat(series).extracting(row -> row.id().day())
                .containsExactly(DAY, DAY.plusDays(1), DAY.plusDays(2));
        assertThat(series).allSatisfy(row -> assertThat(row.id().userId()).isEqualTo(USER_ID));
    }

    @Test
    @DisplayName("deleteByIdUserId erases only that user's series")
    void deleteErasesUserSeries() {
        UUID otherUser = UUID.randomUUID();
        persistRow(USER_ID, DAY, 1);
        persistRow(USER_ID, DAY.plusDays(1), 2);
        persistRow(otherUser, DAY, 3);
        entityManager.flush();

        repository.deleteByIdUserId(USER_ID);
        entityManager.flush();
        entityManager.clear();

        assertThat(repository.findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(USER_ID, DAY.minusYears(1), DAY.plusYears(1)))
                .isEmpty();
        assertThat(repository.findByIdUserIdAndIdDayBetweenOrderByIdDayAsc(otherUser, DAY.minusYears(1), DAY.plusYears(1)))
                .hasSize(1);
    }

    private void persistRow(UUID userId, LocalDate day, long tokens) {
        UsageDaily row = UsageDaily.emptyFor(userId, day);
        row.record(tokens, tokens);
        repository.save(row);
    }
}
