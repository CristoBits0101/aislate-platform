package com.aislate.content.shared.outbox;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Polling publisher half of the Transactional Outbox pattern.
 *
 * <p>Runs on a fixed delay, drains pending rows in order and publishes them
 * to the {@code content.events} topic wrapped in the shared envelope. A
 * failed send stops the batch and leaves the row unpublished, so it is
 * retried on the next tick — delivery is therefore at-least-once, with a
 * stable eventId (the outbox row id) letting downstream consumers dedupe.
 *
 * <p>Disabled in tests via {@code content.outbox.enabled=false}; the test
 * suite never needs a broker.
 */
@Component
@ConditionalOnProperty(name = "content.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String contentEventsTopic;

    public OutboxRelay(
            OutboxRepository outbox,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${content.kafka.topics.content-events}") String contentEventsTopic) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.contentEventsTopic = contentEventsTopic;
    }

    @Scheduled(fixedDelayString = "${content.outbox.poll-interval-ms:1000}")
    @Transactional
    public void relay() {
        for (OutboxEvent event : outbox.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                kafkaTemplate.send(contentEventsTopic, event.aggregateId(), toEnvelopeJson(event))
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
                outbox.save(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Outbox relay interrupted, will resume on next tick");
                return;
            } catch (Exception e) {
                // Keep ordering per aggregate: stop the batch, retry next tick.
                log.warn("Failed to publish outbox event {} to {}: {}", event.id(), contentEventsTopic, e.getMessage());
                return;
            }
        }
    }

    private String toEnvelopeJson(OutboxEvent event) throws Exception {
        ObjectNode envelope = objectMapper.createObjectNode();
        envelope.put("eventId", event.id().toString());
        envelope.put("eventType", event.eventType());
        envelope.put("occurredAt", event.createdAt().toString());
        envelope.put("aggregateId", event.aggregateId());
        envelope.set("payload", objectMapper.readTree(event.payload()));
        return objectMapper.writeValueAsString(envelope);
    }
}
