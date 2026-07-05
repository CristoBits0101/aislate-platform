package com.aislate.identity.application.port.in;

import java.util.UUID;

import com.aislate.identity.domain.model.DeletionReason;

/** Inbound port for requesting account deletion. */
public interface DeleteUserUseCase {

    void delete(DeleteUserCommand command);

    record DeleteUserCommand(UUID userId, DeletionReason reason) {
    }
}
