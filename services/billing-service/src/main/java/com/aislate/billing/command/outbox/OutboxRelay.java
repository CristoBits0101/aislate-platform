package com.aislate.billing.command.outbox;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Polling publisher half of the Transactional Outbox pattern.
 *
 * <p>Runs on a fixed delay, drains pending rows in order and publishes them to
 * the {@code llm.quota} topic wrapped in the shared envelope. A failed send
 * stops the batch and leaves the row unpublished, so it is retried on the next
 * tick — delivery is therefore at-least-once, with a stable eventId (the
 * outbox row id) letting downstream consumers dedupe.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String quotaTopic;

    public OutboxRelay(
            OutboxRepository outbox,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${billing.kafka.topics.llm-quota}") String quotaTopic) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.quotaTopic = quotaTopic;
    }

    @Scheduled(fixedDelayString = "${billing.outbox.poll-interval-ms:1000}")
    @Transactional
    public void relay() {
        for (OutboxEvent event : outbox.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                kafkaTemplate.send(quotaTopic, event.aggregateId(), toEnvelopeJson(event))
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
                outbox.save(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Outbox relay interrupted, will resume on next tick");
                return;
            } catch (Exception e) {
                // Keep ordering per aggregate: stop the batch, retry next tick.
                log.warn("Failed to publish outbox event {} to {}: {}", event.id(), quotaTopic, e.getMessage());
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
