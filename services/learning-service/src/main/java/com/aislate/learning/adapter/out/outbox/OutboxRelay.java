package com.aislate.learning.adapter.out.outbox;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Polling relay completing the Transactional Outbox pattern.
 *
 * <p>Periodically loads unpublished outbox rows, publishes them to Kafka
 * (keyed by aggregate id so reviews of one deck stay ordered within a
 * partition) and stamps {@code published_at}. Sends are awaited so a broker
 * failure leaves the row pending and it is retried on the next tick, giving
 * at-least-once delivery; consumers deduplicate with {@code eventId}.</p>
 *
 * <p>Disabled in tests via {@code learning.outbox.relay.enabled=false}.</p>
 */
@Component
@ConditionalOnProperty(name = "learning.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final SpringDataOutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public OutboxRelay(
            SpringDataOutboxRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${learning.events.topic:learning.events}") String topic) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${learning.outbox.relay.poll-interval-ms:2000}")
    @Transactional
    public void relayPendingMessages() {
        List<OutboxMessageJpaEntity> pending = repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAsc();
        for (OutboxMessageJpaEntity message : pending) {
            try {
                kafkaTemplate.send(topic, message.getAggregateId(), message.getPayload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                message.markPublished(Instant.now());
                repository.save(message);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Failed to publish outbox message {} ({}), will retry",
                        message.getId(), message.getEventType(), e);
                // Stop the batch, ordering per aggregate must not be broken
                return;
            }
        }
    }
}
