package com.aislate.learning.application.port.in;

import java.util.UUID;

/**
 * Inbound port: purge every deck and card of a user.
 *
 * <p>This is the learning-service step of the choreographed GDPR erasure
 * saga: it is triggered by the {@code user.deleted.v1} event and must be
 * idempotent because Kafka delivery is at-least-once. The {@code eventId}
 * of the triggering event is the idempotency key.</p>
 */
public interface DeleteUserDataUseCase {

    void deleteUserData(DeleteUserDataCommand command);

    record DeleteUserDataCommand(UUID eventId, UUID userId) {
    }
}
