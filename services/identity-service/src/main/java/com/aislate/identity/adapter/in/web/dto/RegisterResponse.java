package com.aislate.identity.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;

/** Response body for {@code POST /api/auth/register}. */
public record RegisterResponse(
        UUID userId,
        String email,
        String status,
        Instant registeredAt) {
}
