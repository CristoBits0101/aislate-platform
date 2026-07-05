package com.aislate.identity.adapter.in.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.aislate.identity.adapter.in.web.dto.LoginRequest;
import com.aislate.identity.adapter.in.web.dto.RefreshRequest;
import com.aislate.identity.adapter.in.web.dto.RegisterRequest;
import com.aislate.identity.adapter.in.web.dto.RegisterResponse;
import com.aislate.identity.adapter.in.web.dto.TokenResponse;
import com.aislate.identity.application.port.in.AuthenticateUserUseCase;
import com.aislate.identity.application.port.in.RefreshTokenUseCase;
import com.aislate.identity.application.port.in.RegisterUserUseCase;

import jakarta.validation.Valid;

/** Public authentication endpoints. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final RegisterUserUseCase registerUser;
    private final AuthenticateUserUseCase authenticateUser;
    private final RefreshTokenUseCase refreshToken;

    public AuthController(
            RegisterUserUseCase registerUser,
            AuthenticateUserUseCase authenticateUser,
            RefreshTokenUseCase refreshToken) {
        this.registerUser = registerUser;
        this.authenticateUser = authenticateUser;
        this.refreshToken = refreshToken;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return WebMapper.toResponse(registerUser.register(WebMapper.toCommand(request)));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return WebMapper.toResponse(authenticateUser.authenticate(WebMapper.toCommand(request)));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return WebMapper.toResponse(refreshToken.refresh(WebMapper.toCommand(request)));
    }
}
