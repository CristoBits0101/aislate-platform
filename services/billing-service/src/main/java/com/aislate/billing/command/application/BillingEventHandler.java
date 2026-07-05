package com.aislate.billing.command.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import com.aislate.billing.common.EnvelopeParser;
import com.aislate.billing.common.EventEnvelope;
import com.aislate.billing.common.EventTypes;
import com.aislate.billing.common.events.TokensConsumedPayload;
import com.aislate.billing.common.events.UserDeletedPayload;
import com.aislate.billing.common.events.UserRegisteredPayload;

/**
 * Kafka-agnostic event handler: routes envelopes to the transactional command
 * service and owns the optimistic-lock retry policy.
 *
 * <p>The retry loop lives here, outside the transaction boundary, because an
 * {@link OptimisticLockingFailureException} marks the current transaction as
 * rollback-only; each attempt must run in a fresh transaction. Three attempts
 * absorb bursts of concurrent usage events for the same user; a still-failing
 * event propagates and is redelivered by Kafka (safe, the consumer is
 * idempotent).
 */
@Component
public class BillingEventHandler {

    static final int MAX_ATTEMPTS = 3;

    private static final Logger log = LoggerFactory.getLogger(BillingEventHandler.class);

    private final QuotaCommandService commandService;
    private final EnvelopeParser parser;

    public BillingEventHandler(QuotaCommandService commandService, EnvelopeParser parser) {
        this.commandService = commandService;
        this.parser = parser;
    }

    public void handle(EventEnvelope envelope) {
        switch (envelope.eventType()) {
            case EventTypes.USER_REGISTERED ->
                    commandService.provisionAccount(envelope, parser.payload(envelope, UserRegisteredPayload.class));
            case EventTypes.TOKENS_CONSUMED ->
                    applyTokensConsumedWithRetry(envelope, parser.payload(envelope, TokensConsumedPayload.class));
            case EventTypes.USER_DELETED ->
                    commandService.deleteUserData(envelope, parser.payload(envelope, UserDeletedPayload.class));
            default -> log.debug("Ignoring unsupported event type {} ({})", envelope.eventType(), envelope.eventId());
        }
    }

    private void applyTokensConsumedWithRetry(EventEnvelope envelope, TokensConsumedPayload payload) {
        for (int attempt = 1; ; attempt++) {
            try {
                commandService.applyTokensConsumed(envelope, payload);
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    log.error("Optimistic lock conflict persisted after {} attempts for event {}",
                            MAX_ATTEMPTS, envelope.eventId());
                    throw e;
                }
                log.warn("Optimistic lock conflict on attempt {}/{} for event {}, retrying",
                        attempt, MAX_ATTEMPTS, envelope.eventId());
            }
        }
    }
}
