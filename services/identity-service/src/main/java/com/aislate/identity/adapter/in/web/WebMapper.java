package com.aislate.identity.adapter.in.web;

import com.aislate.identity.adapter.in.web.dto.LoginRequest;
import com.aislate.identity.adapter.in.web.dto.RefreshRequest;
import com.aislate.identity.adapter.in.web.dto.RegisterRequest;
import com.aislate.identity.adapter.in.web.dto.RegisterResponse;
import com.aislate.identity.adapter.in.web.dto.TokenResponse;
import com.aislate.identity.adapter.in.web.dto.UserResponse;
import com.aislate.identity.application.port.in.AuthenticateUserUseCase.AuthenticateUserCommand;
import com.aislate.identity.application.port.in.GetUserUseCase.UserView;
import com.aislate.identity.application.port.in.RefreshTokenUseCase.RefreshTokenCommand;
import com.aislate.identity.application.port.in.RegisterUserUseCase.RegisterUserCommand;
import com.aislate.identity.application.port.in.RegisterUserUseCase.RegisterUserResult;
import com.aislate.identity.application.port.in.TokenPair;

/**
 * Manual mapper between web DTOs and application commands/results.
 *
 * <p>Kept explicit on purpose: the mapping is trivial and a hand-written
 * mapper documents exactly what crosses the web boundary.</p>
 */
final class WebMapper {

    private WebMapper() {
    }

    static RegisterUserCommand toCommand(RegisterRequest request) {
        return new RegisterUserCommand(request.email(), request.password());
    }

    static AuthenticateUserCommand toCommand(LoginRequest request) {
        return new AuthenticateUserCommand(request.email(), request.password());
    }

    static RefreshTokenCommand toCommand(RefreshRequest request) {
        return new RefreshTokenCommand(request.refreshToken());
    }

    static RegisterResponse toResponse(RegisterUserResult result) {
        return new RegisterResponse(result.userId(), result.email(), result.status(), result.registeredAt());
    }

    static TokenResponse toResponse(TokenPair tokenPair) {
        return new TokenResponse(
                tokenPair.accessToken(),
                tokenPair.tokenType(),
                tokenPair.expiresInSeconds(),
                tokenPair.refreshToken());
    }

    static UserResponse toResponse(UserView view) {
        return new UserResponse(
                view.userId(),
                view.email(),
                view.status(),
                view.roles(),
                view.registeredAt());
    }
}
