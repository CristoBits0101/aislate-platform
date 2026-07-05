package com.aislate.billing.command.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.billing.command.domain.Plan;
import com.aislate.billing.command.domain.QuotaAccount;
import com.aislate.billing.command.domain.QuotaExceeded;
import com.aislate.billing.command.idempotency.ProcessedEvent;
import com.aislate.billing.command.idempotency.ProcessedEventRepository;
import com.aislate.billing.command.outbox.OutboxEvent;
import com.aislate.billing.command.outbox.OutboxRepository;
import com.aislate.billing.command.persistence.QuotaAccountRepository;
import com.aislate.billing.common.EventEnvelope;
import com.aislate.billing.common.EventTypes;
import com.aislate.billing.common.events.TokensConsumedPayload;
import com.aislate.billing.common.events.UserDeletedPayload;
import com.aislate.billing.common.events.UserRegisteredPayload;
import com.aislate.billing.query.projection.UsageDaily;
import com.aislate.billing.query.projection.UsageDailyId;
import com.aislate.billing.query.projection.UsageDailyRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Write-side use cases. Every method is one local transaction that combines:
 *
 * <ol>
 *   <li>the Idempotent Consumer check against {@code processed_events},</li>
 *   <li>the state change on the write model,</li>
 *   <li>the projection update ({@code usage_daily}),</li>
 *   <li>any domain events appended to the transactional outbox.</li>
 * </ol>
 *
 * <p>Either all of it commits or none of it does, which is what makes
 * at-least-once Kafka delivery safe.
 */
@Service
public class QuotaCommandService {

    private static final Logger log = LoggerFactory.getLogger(QuotaCommandService.class);

    private final ProcessedEventRepository processedEvents;
    private final QuotaAccountRepository quotaAccounts;
    private final UsageDailyRepository usageDaily;
    private final OutboxRepository outbox;
    private final ObjectMapper objectMapper;

    public QuotaCommandService(
            ProcessedEventRepository processedEvents,
            QuotaAccountRepository quotaAccounts,
            UsageDailyRepository usageDaily,
            OutboxRepository outbox,
            ObjectMapper objectMapper) {
        this.processedEvents = processedEvents;
        this.quotaAccounts = quotaAccounts;
        this.usageDaily = usageDaily;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    /** Provisions a FREE quota account when a user registers. */
    @Transactional
    public void provisionAccount(EventEnvelope envelope, UserRegisteredPayload payload) {
        if (alreadyProcessed(envelope)) {
            return;
        }
        if (quotaAccounts.findByUserId(payload.userId()).isEmpty()) {
            quotaAccounts.save(QuotaAccount.provision(payload.userId(), Plan.FREE, utcDate(payload.registeredAt())));
            log.info("Provisioned FREE quota account for user {}", payload.userId());
        }
        markProcessed(envelope);
    }

    /**
     * Applies token consumption to the aggregate and to the daily projection.
     *
     * <p>May throw {@link org.springframework.dao.OptimisticLockingFailureException}
     * on concurrent updates of the same account; the caller retries.
     */
    @Transactional
    public void applyTokensConsumed(EventEnvelope envelope, TokensConsumedPayload payload) {
        if (alreadyProcessed(envelope)) {
            return;
        }
        LocalDate day = utcDate(payload.consumedAt());

        // Events across topics are not ordered relative to each other, so a
        // usage event may legitimately arrive before user.registered.v1 has
        // been processed. Provision lazily instead of dropping consumption.
        QuotaAccount account = quotaAccounts.findByUserId(payload.userId())
                .orElseGet(() -> QuotaAccount.provision(payload.userId(), Plan.FREE, day));

        account.consume(payload.inputTokens() + payload.outputTokens(), day);
        account = quotaAccounts.save(account);

        for (QuotaExceeded event : account.pullDomainEvents()) {
            outbox.save(OutboxEvent.of(EventTypes.QUOTA_EXCEEDED, event.userId().toString(), serialize(event)));
            log.info("User {} exceeded quota ({} > {}), enqueued {} to outbox",
                    event.userId(), event.consumed(), event.limit(), EventTypes.QUOTA_EXCEEDED);
        }

        UsageDaily row = usageDaily.findById(new UsageDailyId(payload.userId(), day))
                .orElseGet(() -> UsageDaily.emptyFor(payload.userId(), day));
        row.record(payload.inputTokens(), payload.outputTokens());
        usageDaily.save(row);

        markProcessed(envelope);
    }

    /**
     * GDPR erasure step of the user-deletion saga.
     *
     * <p>identity-service publishes {@code user.deleted.v1} and every service
     * owning personal data erases its share independently and idempotently.
     * Billing erases the quota account and the per-user usage series. There is
     * no orchestrator: the saga is choreographed through the event, and
     * redelivery is harmless because deleting nothing is a no-op.
     */
    @Transactional
    public void deleteUserData(EventEnvelope envelope, UserDeletedPayload payload) {
        if (alreadyProcessed(envelope)) {
            return;
        }
        quotaAccounts.deleteByUserId(payload.userId());
        usageDaily.deleteByIdUserId(payload.userId());
        log.info("Erased billing data for user {} (reason {})", payload.userId(), payload.reason());
        markProcessed(envelope);
    }

    private boolean alreadyProcessed(EventEnvelope envelope) {
        if (processedEvents.existsById(envelope.eventId())) {
            log.debug("Skipping duplicate event {} ({})", envelope.eventId(), envelope.eventType());
            return true;
        }
        return false;
    }

    private void markProcessed(EventEnvelope envelope) {
        processedEvents.save(new ProcessedEvent(envelope.eventId(), Instant.now()));
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize outbox payload", e);
        }
    }

    private static LocalDate utcDate(Instant instant) {
        return instant.atZone(ZoneOffset.UTC).toLocalDate();
    }
}
