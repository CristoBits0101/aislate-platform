package com.aislate.learning.adapter.in.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.learning.application.port.in.DeleteUserDataUseCase;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The messaging handler is exercised without any broker: it is a plain
 * class fed with raw JSON strings, exactly what the Kafka listener passes.
 */
class UserDeletedEventHandlerTest {

    private final List<DeleteUserDataUseCase.DeleteUserDataCommand> received = new ArrayList<>();
    private final DeleteUserDataUseCase useCase = received::add;
    private final UserDeletedEventHandler handler = new UserDeletedEventHandler(useCase, new ObjectMapper());

    @Test
    @DisplayName("dispatches user.deleted.v1 with the envelope eventId as idempotency key")
    void dispatchesUserDeleted() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "user.deleted.v1",
                  "occurredAt": "2026-07-01T10:00:00Z",
                  "aggregateId": "%s",
                  "payload": {
                    "userId": "%s",
                    "requestedAt": "2026-07-01T10:00:00Z",
                    "reason": "GDPR_ERASURE"
                  }
                }
                """.formatted(eventId, userId, userId);

        handler.handle(message);

        assertEquals(1, received.size());
        assertEquals(eventId, received.get(0).eventId());
        assertEquals(userId, received.get(0).userId());
    }

    @Test
    @DisplayName("ignores other event types on the topic")
    void ignoresOtherEventTypes() {
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "user.registered.v1",
                  "occurredAt": "2026-07-01T10:00:00Z",
                  "aggregateId": "abc",
                  "payload": {"userId": "%s", "email": "a@b.c", "registeredAt": "2026-07-01T10:00:00Z"}
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        handler.handle(message);

        assertTrue(received.isEmpty());
    }

    @Test
    @DisplayName("malformed JSON is rejected as an invalid event")
    void rejectsMalformedJson() {
        assertThrows(InvalidEventException.class, () -> handler.handle("this is not json"));
        assertTrue(received.isEmpty());
    }

    @Test
    @DisplayName("a user.deleted.v1 without userId is rejected")
    void rejectsMissingUserId() {
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "user.deleted.v1",
                  "occurredAt": "2026-07-01T10:00:00Z",
                  "aggregateId": "abc",
                  "payload": {"requestedAt": "2026-07-01T10:00:00Z", "reason": "USER_REQUEST"}
                }
                """.formatted(UUID.randomUUID());

        assertThrows(InvalidEventException.class, () -> handler.handle(message));
        assertTrue(received.isEmpty());
    }

    @Test
    @DisplayName("a non-UUID eventId is rejected")
    void rejectsNonUuidEventId() {
        String message = """
                {
                  "eventId": "not-a-uuid",
                  "eventType": "user.deleted.v1",
                  "occurredAt": "2026-07-01T10:00:00Z",
                  "aggregateId": "abc",
                  "payload": {"userId": "%s"}
                }
                """.formatted(UUID.randomUUID());

        assertThrows(InvalidEventException.class, () -> handler.handle(message));
    }
}
