package com.aislate.billing.command.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.aislate.billing.command.application.BillingEventHandler;
import com.aislate.billing.common.EnvelopeParser;
import com.aislate.billing.common.InvalidEventException;

/**
 * Thin adapter for the {@code user.events} topic: deserialize, validate,
 * delegate. All business behavior lives in {@link BillingEventHandler},
 * which is testable without a broker.
 */
@Component
public class UserEventsListener {

    private static final Logger log = LoggerFactory.getLogger(UserEventsListener.class);

    private final BillingEventHandler handler;
    private final EnvelopeParser parser;

    public UserEventsListener(BillingEventHandler handler, EnvelopeParser parser) {
        this.handler = handler;
        this.parser = parser;
    }

    @KafkaListener(topics = "${billing.kafka.topics.user-events}")
    public void onMessage(String message) {
        try {
            handler.handle(parser.parse(message));
        } catch (InvalidEventException e) {
            // Poison pill: a malformed record will never parse, skip it.
            log.error("Dropping invalid record from user.events: {}", e.getMessage());
        }
    }
}
