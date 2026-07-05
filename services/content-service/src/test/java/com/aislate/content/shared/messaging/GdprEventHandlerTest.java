package com.aislate.content.shared.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.content.testsupport.InMemoryProcessedEvents;
import com.aislate.content.testsupport.RecordingEraser;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Unit test of the GDPR erasure handler with in-memory fakes: no Spring, no
 * Kafka, no database. Verifies fan-out to every slice and Idempotent
 * Consumer semantics (a redelivered eventId is a no-op).
 */
class GdprEventHandlerTest {

    private static final UUID USER_ID = UUID.fromString("7f9d2c5e-4b1a-4f6d-9c3e-8a5b6d7e0f12");

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private InMemoryProcessedEvents processedEvents;
    private RecordingEraser templatesEraser;
    private RecordingEraser publicationsEraser;
    private RecordingEraser socialPostsEraser;
    private GdprEventHandler handler;

    @BeforeEach
    void setUp() {
        processedEvents = new InMemoryProcessedEvents();
        templatesEraser = new RecordingEraser(2);
        publicationsEraser = new RecordingEraser(1);
        socialPostsEraser = new RecordingEraser(3);
        handler = new GdprEventHandler(
                processedEvents,
                List.of(templatesEraser, publicationsEraser, socialPostsEraser),
                new EnvelopeParser(objectMapper));
    }

    @Test
    @DisplayName("user.deleted.v1 erases the user's content in every slice")
    void erasesAcrossAllSlices() {
        handler.handle(userDeletedEnvelope(UUID.randomUUID()));

        assertThat(templatesEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(publicationsEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(socialPostsEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(processedEvents.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("a redelivered eventId is skipped (idempotent consumer)")
    void duplicateDeliveryIsNoOp() {
        UUID eventId = UUID.randomUUID();

        handler.handle(userDeletedEnvelope(eventId));
        handler.handle(userDeletedEnvelope(eventId));

        assertThat(templatesEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(publicationsEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(socialPostsEraser.erasedUsers()).containsExactly(USER_ID);
        assertThat(processedEvents.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("a distinct event for the same user erases again (idempotency is per event, not per user)")
    void distinctEventsAreBothProcessed() {
        handler.handle(userDeletedEnvelope(UUID.randomUUID()));
        handler.handle(userDeletedEnvelope(UUID.randomUUID()));

        assertThat(templatesEraser.erasedUsers()).containsExactly(USER_ID, USER_ID);
        assertThat(processedEvents.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("other event types on the topic are ignored")
    void ignoresOtherEventTypes() {
        EventEnvelope other = new EventEnvelope(
                UUID.randomUUID(), "user.registered.v1", Instant.now(),
                USER_ID.toString(), objectMapper.createObjectNode());

        handler.handle(other);

        assertThat(templatesEraser.erasedUsers()).isEmpty();
        assertThat(processedEvents.count()).isZero();
    }

    private EventEnvelope userDeletedEnvelope(UUID eventId) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("userId", USER_ID.toString());
        payload.put("requestedAt", "2026-07-04T12:00:00Z");
        payload.put("reason", "GDPR_ERASURE");
        return new EventEnvelope(eventId, "user.deleted.v1", Instant.now(), USER_ID.toString(), payload);
    }
}
