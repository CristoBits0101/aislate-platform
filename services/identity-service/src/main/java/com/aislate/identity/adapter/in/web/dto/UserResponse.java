package com.aislate.identity.adapter.in.web.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Response body for {@code GET /api/users/me}. */
public record UserResponse(
        UUID userId,
        String email,
        String status,
        Set<String> roles,
        Instant registeredAt) {
}
