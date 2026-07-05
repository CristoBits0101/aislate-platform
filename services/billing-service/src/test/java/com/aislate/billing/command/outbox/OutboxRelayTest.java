package com.aislate.billing.command.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import com.aislate.billing.testsupport.Events;
import com.fasterxml.jackson.databind.JsonNode;

/** Unit tests of the outbox relay with a mocked Kafka producer. */
class OutboxRelayTest {

    private static final String TOPIC = "llm.quota";

    private InMemoryOutboxForRelay outbox;
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        outbox = new InMemoryOutboxForRelay();
        relay = new OutboxRelay(outbox, kafkaTemplate, Events.MAPPER, TOPIC);
    }

    @Test
    @DisplayName("publishes pending rows wrapped in the contract envelope and marks them published")
    void publishesPendingRows() throws Exception {
        OutboxEvent event = outbox.save(OutboxEvent.of(
                "llm.quota-exceeded.v1", "user-1", "{\"userId\":\"u\",\"limit\":100000}"));
        when(kafkaTemplate.send(eq(TOPIC), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        relay.relay();

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(kafkaTemplate).send(eq(TOPIC), eq("user-1"), value.capture());
        JsonNode envelope = Events.MAPPER.readTree(value.getValue());
        assertThat(envelope.get("eventId").asText()).isEqualTo(event.id().toString());
        assertThat(envelope.get("eventType").asText()).isEqualTo("llm.quota-exceeded.v1");
        assertThat(envelope.get("aggregateId").asText()).isEqualTo("user-1");
        assertThat(envelope.get("payload").get("limit").asLong()).isEqualTo(100000);
        assertThat(outbox.pending()).isEmpty();
    }

    @Test
    @DisplayName("a failed send leaves the row pending for the next tick")
    void failedSendLeavesRowPending() {
        outbox.save(OutboxEvent.of("llm.quota-exceeded.v1", "user-1", "{}"));
        when(kafkaTemplate.send(eq(TOPIC), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        relay.relay();

        assertThat(outbox.pending()).hasSize(1);
    }

    /** Local fake keeping the relay test independent from the JPA repository. */
    private static class InMemoryOutboxForRelay implements OutboxRepository {

        private final java.util.List<OutboxEvent> events = new java.util.ArrayList<>();

        @Override
        public OutboxEvent save(OutboxEvent event) {
            events.removeIf(existing -> existing.id().equals(event.id()));
            events.add(event);
            return event;
        }

        @Override
        public java.util.List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc() {
            return pending();
        }

        java.util.List<OutboxEvent> pending() {
            return events.stream().filter(event -> event.publishedAt() == null).limit(50).toList();
        }
    }
}
