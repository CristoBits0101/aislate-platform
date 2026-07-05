package com.aislate.content.shared.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.aislate.content.shared.ContentNotFoundException;
import com.aislate.content.shared.InvalidTransitionException;

/**
 * Maps API errors to RFC 7807 Problem Details responses, shared by all
 * slices so the error contract is uniform across the service.
 *
 * <p>Identity note: this service sits behind the gateway, which has already
 * validated the JWT and forwards the caller identity as the {@code X-User-Id}
 * header. A request that reaches us without that header did not come through
 * the gateway, so it is answered with 401.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final URI NOT_FOUND_TYPE = URI.create("https://aislate.dev/problems/content-not-found");
    private static final URI INVALID_TRANSITION_TYPE = URI.create("https://aislate.dev/problems/invalid-content-transition");
    private static final URI BAD_REQUEST_TYPE = URI.create("https://aislate.dev/problems/invalid-request");
    private static final URI UNAUTHENTICATED_TYPE = URI.create("https://aislate.dev/problems/unauthenticated");

    @ExceptionHandler(ContentNotFoundException.class)
    public ProblemDetail handleNotFound(ContentNotFoundException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        problem.setType(NOT_FOUND_TYPE);
        problem.setTitle("Content not found");
        return problem;
    }

    @ExceptionHandler(InvalidTransitionException.class)
    public ProblemDetail handleInvalidTransition(InvalidTransitionException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        problem.setType(INVALID_TRANSITION_TYPE);
        problem.setTitle("Invalid content state transition");
        problem.setProperty("currentStatus", e.currentStatus().name());
        problem.setProperty("action", e.action());
        return problem;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Missing required header '%s'".formatted(e.getHeaderName()));
        problem.setType(UNAUTHENTICATED_TYPE);
        problem.setTitle("Unauthenticated");
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(error -> "%s: %s".formatted(error.getField(), error.getDefaultMessage()))
                .sorted()
                .reduce((a, b) -> a + "; " + b)
                .orElse("Request body validation failed");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setType(BAD_REQUEST_TYPE);
        problem.setTitle("Invalid request");
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Parameter '%s' has an invalid value".formatted(e.getName()));
        problem.setType(BAD_REQUEST_TYPE);
        problem.setTitle("Invalid request");
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadRequest(IllegalArgumentException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        problem.setType(BAD_REQUEST_TYPE);
        problem.setTitle("Invalid request");
        return problem;
    }
}
