package com.aislate.identity.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.identity.application.exception.UserNotFoundException;
import com.aislate.identity.application.port.in.DeleteUserUseCase;
import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.OutboxPort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/**
 * Handles a deletion request for a user account.
 *
 * <p>The aggregate transitions to {@code PENDING_DELETION}, all live refresh
 * tokens are revoked and a {@code user.deleted.v1} event is appended to the
 * outbox in the same transaction so downstream services can erase data.</p>
 */
@Service
@Transactional
public class DeleteUserService implements DeleteUserUseCase {

    private final UserRepositoryPort userRepository;
    private final RefreshTokenStorePort refreshTokenStore;
    private final OutboxPort outbox;
    private final ClockPort clock;

    public DeleteUserService(
            UserRepositoryPort userRepository,
            RefreshTokenStorePort refreshTokenStore,
            OutboxPort outbox,
            ClockPort clock) {
        this.userRepository = userRepository;
        this.refreshTokenStore = refreshTokenStore;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Override
    public void delete(DeleteUserCommand command) {
        UserId userId = new UserId(command.userId());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(command.userId()));
        user.markForDeletion(command.reason(), clock.now());
        userRepository.save(user);
        user.pullDomainEvents().forEach(outbox::append);
        refreshTokenStore.revokeAllForUser(userId, clock.now());
    }
}
