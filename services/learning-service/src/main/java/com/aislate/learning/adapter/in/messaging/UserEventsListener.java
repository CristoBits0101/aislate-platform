package com.aislate.learning.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Thin adapter for the {@code user.events} topic: it only receives the raw
 * record and delegates to {@link UserDeletedEventHandler}, which holds all
 * the (broker-free, testable) logic.
 *
 * <p>Malformed records are poison pills: they will never parse, so they are
 * logged and skipped instead of blocking the partition.</p>
 */
@Component
public class UserEventsListener {

    private static final Logger log = LoggerFactory.getLogger(UserEventsListener.class);

    private final UserDeletedEventHandler handler;

    public UserEventsListener(UserDeletedEventHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(topics = "${learning.kafka.topics.user-events:user.events}")
    public void onMessage(String message) {
        try {
            handler.handle(message);
        } catch (InvalidEventException e) {
            log.error("Dropping invalid record from user.events: {}", e.getMessage());
        }
    }
}
