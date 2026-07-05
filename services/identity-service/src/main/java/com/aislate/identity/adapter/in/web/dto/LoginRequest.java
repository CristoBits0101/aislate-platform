package com.aislate.identity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Request body for {@code POST /api/auth/login}. */
public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password) {
}
