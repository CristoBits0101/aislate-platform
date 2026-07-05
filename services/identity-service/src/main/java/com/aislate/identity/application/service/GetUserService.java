package com.aislate.identity.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.identity.application.exception.UserNotFoundException;
import com.aislate.identity.application.port.in.GetUserUseCase;
import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/** Read-only use case returning the profile of a user. */
@Service
@Transactional(readOnly = true)
public class GetUserService implements GetUserUseCase {

    private final UserRepositoryPort userRepository;

    public GetUserService(UserRepositoryPort userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserView getById(UUID userId) {
        User user = userRepository.findById(new UserId(userId))
                .orElseThrow(() -> new UserNotFoundException(userId));
        return new UserView(
                user.id().value(),
                user.email().value(),
                user.status().name(),
                user.roles(),
                user.registeredAt());
    }
}
