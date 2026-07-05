package com.aislate.identity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Request body for {@code POST /api/auth/refresh}. */
public record RefreshRequest(
        @NotBlank String refreshToken) {
}
