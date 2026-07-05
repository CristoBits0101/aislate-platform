package com.aislate.learning.adapter.in.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.aislate.learning.application.exception.DeckNotFoundException;
import com.aislate.learning.domain.exception.CardNotFoundException;
import com.aislate.learning.domain.exception.DeckFullException;
import com.aislate.learning.domain.exception.DuplicateCardException;
import com.aislate.learning.domain.exception.InvalidQualityException;

/**
 * Translates domain and application exceptions into RFC 7807 Problem Details
 * responses, keeping HTTP concerns out of the inner layers.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more request fields are invalid");
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException e) {
        return problem(HttpStatus.BAD_REQUEST, "Missing header",
                "Required header '" + e.getHeaderName() + "' is missing");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid parameter",
                "Parameter '" + e.getName() + "' has an invalid value");
    }

    @ExceptionHandler(InvalidQualityException.class)
    public ProblemDetail handleInvalidQuality(InvalidQualityException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid review quality", e.getMessage());
    }

    @ExceptionHandler(DeckFullException.class)
    public ProblemDetail handleDeckFull(DeckFullException e) {
        return problem(HttpStatus.CONFLICT, "Deck is full", e.getMessage());
    }

    @ExceptionHandler(DuplicateCardException.class)
    public ProblemDetail handleDuplicateCard(DuplicateCardException e) {
        return problem(HttpStatus.CONFLICT, "Duplicate card", e.getMessage());
    }

    @ExceptionHandler(DeckNotFoundException.class)
    public ProblemDetail handleDeckNotFound(DeckNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Deck not found", e.getMessage());
    }

    @ExceptionHandler(CardNotFoundException.class)
    public ProblemDetail handleCardNotFound(CardNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Card not found", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        log.error("Unhandled exception", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "An unexpected error occurred");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
