package com.aislate.learning.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;

/** Representation of a card and its SM-2 schedule returned by the API. */
public record CardResponse(
        UUID id,
        String front,
        String back,
        double easinessFactor,
        int repetitions,
        int intervalDays,
        Instant dueAt) {
}
