package com.aislate.billing.command.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

import com.aislate.billing.common.EnvelopeParser;
import com.aislate.billing.common.EventEnvelope;
import com.aislate.billing.testsupport.Events;
import com.aislate.billing.testsupport.InMemoryOutbox;
import com.aislate.billing.testsupport.InMemoryProcessedEvents;
import com.aislate.billing.testsupport.InMemoryQuotaAccounts;
import com.aislate.billing.testsupport.InMemoryUsageDaily;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Unit tests of the handler wired to a real command service over in-memory
 * fakes. No Kafka broker or Spring context involved.
 */
class BillingEventHandlerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-07-04T10:15:30Z");

    private InMemoryQuotaAccounts quotaAccounts;
    private InMemoryProcessedEvents processedEvents;
    private BillingEventHandler handler;

    @BeforeEach
    void setUp() {
        quotaAccounts = new InMemoryQuotaAccounts();
        processedEvents = new InMemoryProcessedEvents();
        ObjectMapper mapper = Events.MAPPER;
        QuotaCommandService service = new QuotaCommandService(
                processedEvents, quotaAccounts, new InMemoryUsageDaily(), new InMemoryOutbox(), mapper);
        handler = new BillingEventHandler(service, new EnvelopeParser(mapper));
    }

    @Test
    @DisplayName("routes user.registered.v1 to account provisioning")
    void routesRegistration() {
        handler.handle(Events.userRegistered(UUID.randomUUID(), USER_ID, NOW));

        assertThat(quotaAccounts.findByUserId(USER_ID)).isPresent();
    }

    @Test
    @DisplayName("delivering the same envelope twice results in one application (idempotent consumer)")
    void duplicateDeliveryIsIdempotent() {
        EventEnvelope envelope = Events.tokensConsumed(UUID.randomUUID(), USER_ID, 100, 200, NOW);

        handler.handle(envelope);
        handler.handle(envelope);

        assertThat(quotaAccounts.findByUserId(USER_ID).orElseThrow().consumedTokens()).isEqualTo(300);
        assertThat(processedEvents.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("retries tokens-consumed on optimistic lock conflict and succeeds")
    void retriesOnOptimisticLockConflict() {
        quotaAccounts.failNextSavesWithOptimisticLock(2);

        handler.handle(Events.tokensConsumed(UUID.randomUUID(), USER_ID, 100, 0, NOW));

        assertThat(quotaAccounts.saveAttempts()).isEqualTo(3);
        assertThat(quotaAccounts.findByUserId(USER_ID).orElseThrow().consumedTokens()).isEqualTo(100);
    }

    @Test
    @DisplayName("gives up after three optimistic lock conflicts so Kafka redelivers")
    void givesUpAfterMaxAttempts() {
        quotaAccounts.failNextSavesWithOptimisticLock(3);

        assertThatExceptionOfType(OptimisticLockingFailureException.class)
                .isThrownBy(() -> handler.handle(Events.tokensConsumed(UUID.randomUUID(), USER_ID, 100, 0, NOW)));

        assertThat(quotaAccounts.saveAttempts()).isEqualTo(3);
        assertThat(processedEvents.count()).isZero();
    }

    @Test
    @DisplayName("unknown event types are ignored")
    void ignoresUnknownEventTypes() {
        EventEnvelope unknown = new EventEnvelope(
                UUID.randomUUID(), "user.email-changed.v1", NOW, USER_ID.toString(),
                Events.MAPPER.createObjectNode());

        handler.handle(unknown);

        assertThat(processedEvents.count()).isZero();
        assertThat(quotaAccounts.count()).isZero();
    }
}
