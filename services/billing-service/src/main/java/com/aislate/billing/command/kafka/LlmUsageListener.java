package com.aislate.billing.command.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.aislate.billing.command.application.BillingEventHandler;
import com.aislate.billing.common.EnvelopeParser;
import com.aislate.billing.common.InvalidEventException;

/**
 * Thin adapter for the {@code llm.usage} topic: deserialize, validate,
 * delegate. See {@link UserEventsListener} for the rationale.
 */
@Component
public class LlmUsageListener {

    private static final Logger log = LoggerFactory.getLogger(LlmUsageListener.class);

    private final BillingEventHandler handler;
    private final EnvelopeParser parser;

    public LlmUsageListener(BillingEventHandler handler, EnvelopeParser parser) {
        this.handler = handler;
        this.parser = parser;
    }

    @KafkaListener(topics = "${billing.kafka.topics.llm-usage}")
    public void onMessage(String message) {
        try {
            handler.handle(parser.parse(message));
        } catch (InvalidEventException e) {
            // Poison pill: a malformed record will never parse, skip it.
            log.error("Dropping invalid record from llm.usage: {}", e.getMessage());
        }
    }
}
