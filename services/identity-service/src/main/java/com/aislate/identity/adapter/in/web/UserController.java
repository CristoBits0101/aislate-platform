package com.aislate.identity.adapter.in.web;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.aislate.identity.adapter.in.web.dto.UserResponse;
import com.aislate.identity.application.port.in.DeleteUserUseCase;
import com.aislate.identity.application.port.in.DeleteUserUseCase.DeleteUserCommand;
import com.aislate.identity.application.port.in.GetUserUseCase;
import com.aislate.identity.domain.model.DeletionReason;

/**
 * Endpoints operating on the authenticated user.
 *
 * <p>The principal name is the user id from the validated access token
 * ({@code sub} claim), set by the JWT authentication filter.</p>
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final GetUserUseCase getUser;
    private final DeleteUserUseCase deleteUser;

    public UserController(GetUserUseCase getUser, DeleteUserUseCase deleteUser) {
        this.getUser = getUser;
        this.deleteUser = deleteUser;
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        return WebMapper.toResponse(getUser.getById(userId));
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMe(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        deleteUser.delete(new DeleteUserCommand(userId, DeletionReason.USER_REQUEST));
    }
}
