package com.aislate.billing.query.api;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.aislate.billing.query.application.QuotaAccountNotFoundException;

/** Maps API errors to RFC 9457 Problem Details responses. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final URI NOT_FOUND_TYPE = URI.create("https://aislate.dev/problems/quota-account-not-found");
    private static final URI BAD_REQUEST_TYPE = URI.create("https://aislate.dev/problems/invalid-request");

    @ExceptionHandler(QuotaAccountNotFoundException.class)
    public ProblemDetail handleNotFound(QuotaAccountNotFoundException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        problem.setType(NOT_FOUND_TYPE);
        problem.setTitle("Quota account not found");
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadRequest(IllegalArgumentException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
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
}
