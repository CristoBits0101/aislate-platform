package com.aislate.gateway.fallback;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local fallback target for the AI route circuit breaker. Returns an RFC 9457
 * Problem Details document instead of a raw connection error, so clients get
 * a stable, parseable contract when the AI service is down or the circuit is
 * open.
 */
@RestController
public class AiFallbackController {

    private static final URI TYPE = URI.create("https://aislate.dev/problems/ai-unavailable");

    @RequestMapping("/fallback/ai")
    public ResponseEntity<ProblemDetail> aiUnavailable() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problem.setType(TYPE);
        problem.setTitle("AI service unavailable");
        problem.setDetail("The AI service is temporarily unavailable. Please retry in a few seconds.");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "10")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
