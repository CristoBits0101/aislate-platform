package com.aislate.learning.adapter.in.messaging;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.aislate.learning.application.port.in.DeleteUserDataUseCase;
import com.aislate.learning.application.port.in.DeleteUserDataUseCase.DeleteUserDataCommand;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Deserializes {@code user.events} envelopes and dispatches
 * {@code user.deleted.v1} to {@link DeleteUserDataUseCase}.
 *
 * <p>Kept separate from the {@code @KafkaListener} so the parsing and
 * dispatch logic is testable without a broker. Other event types on the
 * topic (e.g. {@code user.registered.v1}) are ignored.</p>
 */
@Component
public class UserDeletedEventHandler {

    private static final Logger log = LoggerFactory.getLogger(UserDeletedEventHandler.class);

    static final String USER_DELETED_EVENT_TYPE = "user.deleted.v1";

    private final DeleteUserDataUseCase deleteUserData;
    private final ObjectMapper objectMapper;

    public UserDeletedEventHandler(DeleteUserDataUseCase deleteUserData, ObjectMapper objectMapper) {
        this.deleteUserData = deleteUserData;
        this.objectMapper = objectMapper;
    }

    /**
     * @param message raw JSON envelope as defined in
     *                {@code contracts/events/envelope.schema.json}
     * @throws InvalidEventException if the message is not a valid envelope
     */
    public void handle(String message) {
        JsonNode envelope = parse(message);
        String eventType = text(envelope, "eventType");
        if (!USER_DELETED_EVENT_TYPE.equals(eventType)) {
            log.debug("Ignoring event of type {}", eventType);
            return;
        }
        UUID eventId = uuid(envelope, "eventId");
        JsonNode payload = envelope.path("payload");
        UUID userId = uuid(payload, "userId");
        deleteUserData.deleteUserData(new DeleteUserDataCommand(eventId, userId));
    }

    private JsonNode parse(String message) {
        try {
            return objectMapper.readTree(message);
        } catch (Exception e) {
            throw new InvalidEventException("Malformed JSON envelope", e);
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new InvalidEventException("Missing or invalid field '" + field + "'", null);
        }
        return value.asText();
    }

    private UUID uuid(JsonNode node, String field) {
        try {
            return UUID.fromString(text(node, field));
        } catch (IllegalArgumentException e) {
            throw new InvalidEventException("Field '" + field + "' is not a UUID", e);
        }
    }
}
