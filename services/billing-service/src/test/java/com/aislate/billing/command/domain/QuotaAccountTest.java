package com.aislate.billing.command.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuotaAccountTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 7, 4);

    @Test
    @DisplayName("normal consumption accumulates and raises no event")
    void consumeWithinLimit() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);

        account.consume(40_000, DAY);
        account.consume(50_000, DAY);

        assertThat(account.consumedTokens()).isEqualTo(90_000);
        assertThat(account.remainingTokens()).isEqualTo(10_000);
        assertThat(account.isExceeded()).isFalse();
        assertThat(account.pullDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("crossing the monthly limit raises a single QuotaExceeded event")
    void consumeBeyondLimitRaisesEvent() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);

        account.consume(90_000, DAY);
        account.consume(20_000, DAY);

        List<QuotaExceeded> events = account.pullDomainEvents();
        assertThat(events).hasSize(1);
        QuotaExceeded event = events.get(0);
        assertThat(event.userId()).isEqualTo(USER_ID);
        assertThat(event.quotaType()).isEqualTo(QuotaExceeded.MONTHLY_TOKENS);
        assertThat(event.limit()).isEqualTo(Plan.FREE.monthlyTokenLimit());
        assertThat(event.consumed()).isEqualTo(110_000);
        assertThat(event.windowEndsAt())
                .isEqualTo(LocalDate.of(2026, 8, 1).atStartOfDay(ZoneOffset.UTC).toInstant());
        assertThat(account.isExceeded()).isTrue();
    }

    @Test
    @DisplayName("consumption after the limit was already crossed raises no duplicate event")
    void noDuplicateEventOnceExceeded() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);

        account.consume(150_000, DAY);
        account.pullDomainEvents();
        account.consume(10_000, DAY);

        assertThat(account.pullDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("a new calendar month renews the window and resets consumption")
    void windowRenewal() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);
        account.consume(150_000, DAY);
        account.pullDomainEvents();

        LocalDate nextMonth = LocalDate.of(2026, 8, 15);
        account.consume(1_000, nextMonth);

        assertThat(account.windowStart()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(account.consumedTokens()).isEqualTo(1_000);
        assertThat(account.isExceeded()).isFalse();
        assertThat(account.pullDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("the exceeded flag can trigger again in a renewed window")
    void eventCanFireAgainAfterRenewal() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);
        account.consume(150_000, DAY);
        account.pullDomainEvents();

        account.consume(150_000, LocalDate.of(2026, 8, 15));

        assertThat(account.pullDomainEvents()).hasSize(1);
    }

    @Test
    @DisplayName("negative token amounts are rejected")
    void negativeTokensRejected() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.FREE, DAY);

        assertThatIllegalArgumentException().isThrownBy(() -> account.consume(-1, DAY));
    }

    @Test
    @DisplayName("provisioning aligns the window to the first day of the month")
    void provisionAlignsWindow() {
        QuotaAccount account = QuotaAccount.provision(USER_ID, Plan.PRO, LocalDate.of(2026, 7, 20));

        assertThat(account.windowStart()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(account.monthlyTokenLimit()).isEqualTo(Plan.PRO.monthlyTokenLimit());
        assertThat(account.consumedTokens()).isZero();
    }
}
