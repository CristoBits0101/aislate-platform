package com.aislate.billing.query.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aislate.billing.command.domain.Plan;
import com.aislate.billing.query.application.BillingQueryService;
import com.aislate.billing.query.application.QuotaAccountNotFoundException;
import com.aislate.billing.query.dto.QuotaStatusResponse;
import com.aislate.billing.query.dto.UsageDayResponse;
import com.aislate.billing.query.dto.UsageSeriesResponse;

/** Web-layer test of the read API and its Problem Details error contract. */
@WebMvcTest(BillingQueryController.class)
class BillingQueryControllerTest {

    private static final UUID USER_ID = UUID.fromString("6dfe6bb4-7ce6-4b0b-a3ac-2ff272e05f29");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BillingQueryService queryService;

    @Test
    @DisplayName("GET quota returns the quota status document")
    void quotaStatus() throws Exception {
        when(queryService.quotaFor(USER_ID)).thenReturn(new QuotaStatusResponse(
                USER_ID, Plan.FREE, 100_000, 40_000, 60_000, false,
                LocalDate.of(2026, 7, 1), Instant.parse("2026-08-01T00:00:00Z")));

        mockMvc.perform(get("/api/billing/quota/{userId}", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.plan").value("FREE"))
                .andExpect(jsonPath("$.remainingTokens").value(60_000))
                .andExpect(jsonPath("$.exceeded").value(false));
    }

    @Test
    @DisplayName("unknown user yields a 404 Problem Details response")
    void quotaNotFound() throws Exception {
        when(queryService.quotaFor(USER_ID)).thenThrow(new QuotaAccountNotFoundException(USER_ID));

        mockMvc.perform(get("/api/billing/quota/{userId}", USER_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Quota account not found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET usage returns the daily series for the range")
    void usageSeries() throws Exception {
        LocalDate from = LocalDate.of(2026, 7, 1);
        LocalDate to = LocalDate.of(2026, 7, 4);
        when(queryService.usageFor(USER_ID, from, to)).thenReturn(new UsageSeriesResponse(
                USER_ID, from, to,
                List.of(new UsageDayResponse(from, 100, 200, 300, 2))));

        mockMvc.perform(get("/api/billing/usage/{userId}", USER_ID)
                        .param("from", "2026-07-01")
                        .param("to", "2026-07-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].day").value("2026-07-01"))
                .andExpect(jsonPath("$.days[0].totalTokens").value(300))
                .andExpect(jsonPath("$.days[0].requests").value(2));
    }

    @Test
    @DisplayName("an inverted range yields a 400 Problem Details response")
    void invalidRange() throws Exception {
        when(queryService.usageFor(eq(USER_ID), any(), any()))
                .thenThrow(new IllegalArgumentException("'from' must not be after 'to'"));

        mockMvc.perform(get("/api/billing/usage/{userId}", USER_ID)
                        .param("from", "2026-07-04")
                        .param("to", "2026-07-01"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    @Test
    @DisplayName("a non-UUID user id yields a 400 Problem Details response")
    void invalidUserId() throws Exception {
        mockMvc.perform(get("/api/billing/quota/{userId}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"));
    }
}
