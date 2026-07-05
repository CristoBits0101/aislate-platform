package com.aislate.billing.command.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.billing.command.domain.Plan;
import com.aislate.billing.command.domain.QuotaAccount;
import com.aislate.billing.common.EnvelopeParser;
import com.aislate.billing.common.EventEnvelope;
import com.aislate.billing.common.events.TokensConsumedPayload;
import com.aislate.billing.common.events.UserDeletedPayload;
import com.aislate.billing.common.events.UserRegisteredPayload;
import com.aislate.billing.query.projection.UsageDaily;
import com.aislate.billing.query.projection.UsageDailyId;
import com.aislate.billing.testsupport.Events;
import com.aislate.billing.testsupport.InMemoryOutbox;
import com.aislate.billing.testsupport.InMemoryProcessedEvents;
import com.aislate.billing.testsupport.InMemoryQuotaAccounts;
import com.aislate.billing.testsupport.InMemoryUsageDaily;

/** Unit tests of the write-side use cases against in-memory fakes. */
class QuotaCommandServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-07-04T10:15:30Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 7, 4);

    private InMemoryProcessedEvents processedEvents;
    private InMemoryQuotaAccounts quotaAccounts;
    private InMemoryUsageDaily usageDaily;
    private InMemoryOutbox outbox;
    private EnvelopeParser parser;
    private QuotaCommandService service;

    @BeforeEach
    void setUp() {
        processedEvents = new InMemoryProcessedEvents();
        quotaAccounts = new InMemoryQuotaAccounts();
        usageDaily = new InMemoryUsageDaily();
        outbox = new InMemoryOutbox();
        parser = new EnvelopeParser(Events.MAPPER);
        service = new QuotaCommandService(processedEvents, quotaAccounts, usageDaily, outbox, Events.MAPPER);
    }

    @Test
    @DisplayName("user.registered.v1 provisions a FREE quota account")
    void provisionOnRegistered() {
        EventEnvelope envelope = Events.userRegistered(UUID.randomUUID(), USER_ID, NOW);

        service.provisionAccount(envelope, payload(envelope, UserRegisteredPayload.class));

        QuotaAccount account = quotaAccounts.findByUserId(USER_ID).orElseThrow();
        assertThat(account.plan()).isEqualTo(Plan.FREE);
        assertThat(account.windowStart()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(processedEvents.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("the same eventId processed twice produces a single ledger entry")
    void idempotentConsumption() {
        UUID eventId = UUID.randomUUID();
        EventEnvelope envelope = Events.tokensConsumed(eventId, USER_ID, 100, 200, NOW);
        TokensConsumedPayload payload = payload(envelope, TokensConsumedPayload.class);

        service.applyTokensConsumed(envelope, payload);
        service.applyTokensConsumed(envelope, payload);

        QuotaAccount account = quotaAccounts.findByUserId(USER_ID).orElseThrow();
        assertThat(account.consumedTokens()).isEqualTo(300);
        UsageDaily row = usageDaily.findById(new UsageDailyId(USER_ID, TODAY)).orElseThrow();
        assertThat(row.requests()).isEqualTo(1);
        assertThat(row.inputTokens()).isEqualTo(100);
        assertThat(row.outputTokens()).isEqualTo(200);
        assertThat(processedEvents.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("distinct events accumulate into the same daily projection row")
    void projectionAccumulates() {
        consume(100, 200);
        consume(10, 20);

        UsageDaily row = usageDaily.findById(new UsageDailyId(USER_ID, TODAY)).orElseThrow();
        assertThat(row.inputTokens()).isEqualTo(110);
        assertThat(row.outputTokens()).isEqualTo(220);
        assertThat(row.requests()).isEqualTo(2);
    }

    @Test
    @DisplayName("usage arriving before registration provisions the account lazily")
    void lazyProvisioningOnUsage() {
        consume(50, 50);

        QuotaAccount account = quotaAccounts.findByUserId(USER_ID).orElseThrow();
        assertThat(account.plan()).isEqualTo(Plan.FREE);
        assertThat(account.consumedTokens()).isEqualTo(100);
    }

    @Test
    @DisplayName("crossing the quota writes exactly one llm.quota-exceeded.v1 outbox row")
    void quotaExceededGoesToOutbox() {
        consume(90_000, 0);
        consume(20_000, 0);
        consume(5_000, 0);

        assertThat(outbox.all()).hasSize(1);
        var event = outbox.all().get(0);
        assertThat(event.eventType()).isEqualTo("llm.quota-exceeded.v1");
        assertThat(event.aggregateId()).isEqualTo(USER_ID.toString());
        assertThat(event.payload())
                .contains("\"quotaType\":\"MONTHLY_TOKENS\"")
                .contains("\"limit\":100000")
                .contains("\"consumed\":110000")
                .contains(USER_ID.toString());
    }

    @Test
    @DisplayName("user.deleted.v1 erases the account and the usage series (GDPR saga step)")
    void gdprErasure() {
        consume(100, 200);
        EventEnvelope envelope = Events.userDeleted(UUID.randomUUID(), USER_ID);

        service.deleteUserData(envelope, payload(envelope, UserDeletedPayload.class));

        assertThat(quotaAccounts.findByUserId(USER_ID)).isEmpty();
        assertThat(usageDaily.count()).isZero();
    }

    @Test
    @DisplayName("a duplicated user.deleted.v1 is a harmless no-op")
    void gdprErasureIsIdempotent() {
        EventEnvelope envelope = Events.userDeleted(UUID.randomUUID(), USER_ID);
        UserDeletedPayload payload = payload(envelope, UserDeletedPayload.class);

        service.deleteUserData(envelope, payload);
        service.deleteUserData(envelope, payload);

        assertThat(processedEvents.count()).isEqualTo(1);
    }

    private void consume(long input, long output) {
        EventEnvelope envelope = Events.tokensConsumed(UUID.randomUUID(), USER_ID, input, output, NOW);
        service.applyTokensConsumed(envelope, payload(envelope, TokensConsumedPayload.class));
    }

    private <T> T payload(EventEnvelope envelope, Class<T> type) {
        return parser.payload(envelope, type);
    }
}
