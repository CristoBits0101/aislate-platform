package com.aislate.content.templates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aislate.content.shared.events.ContentEventPublisher;
import com.aislate.content.shared.outbox.OutboxEvent;
import com.aislate.content.shared.outbox.OutboxRepository;

/**
 * Web-layer test of the templates slice: the real controller, use-case
 * handlers, state machine and outbox writer run in-process; only the
 * repositories are mocked. No broker, no database.
 */
@WebMvcTest(TemplateController.class)
@Import({
        CreateTemplate.Handler.class,
        ListMyTemplates.Handler.class,
        UpdateTemplate.Handler.class,
        PublishTemplate.Handler.class,
        ArchiveTemplate.Handler.class,
        ContentEventPublisher.class,
})
class TemplateControllerTest {

    private static final UUID USER_ID = UUID.fromString("2c1a9f3e-5d4b-4a2c-8e7f-1b0d9c8a7654");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TemplateRepository templates;

    @MockitoBean
    private OutboxRepository outbox;

    @Test
    @DisplayName("publishing a draft returns 200 and enqueues content.published.v1 to the outbox")
    void publishDraftEnqueuesOutboxEvent() throws Exception {
        Template draft = Template.draft(USER_ID, "Weekly recap", "Hello {{name}}", Instant.now());
        when(templates.findByIdAndUserId(draft.id(), USER_ID)).thenReturn(Optional.of(draft));
        when(templates.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/content/templates/{id}/publish", draft.id())
                        .header("X-User-Id", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(draft.id().toString()))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(captor.capture());
        OutboxEvent event = captor.getValue();
        assertThat(event.eventType()).isEqualTo("content.published.v1");
        assertThat(event.aggregateId()).isEqualTo(draft.id().toString());
        assertThat(event.payload()).contains("\"contentType\":\"TEMPLATE\"");
        assertThat(event.payload()).contains("\"contentId\":\"" + draft.id() + "\"");
        assertThat(event.payload()).contains("\"userId\":\"" + USER_ID + "\"");
    }

    @Test
    @DisplayName("publishing twice returns 409 problem+json and enqueues nothing")
    void publishTwiceIsConflict() throws Exception {
        Template published = Template.draft(USER_ID, "Weekly recap", "Hello {{name}}", Instant.now());
        published.publish(Instant.now());
        when(templates.findByIdAndUserId(published.id(), USER_ID)).thenReturn(Optional.of(published));

        mockMvc.perform(post("/api/content/templates/{id}/publish", published.id())
                        .header("X-User-Id", USER_ID))
                .andExpect(status().isConflict())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Invalid content state transition"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.currentStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.action").value("publish"));

        verify(outbox, never()).save(any());
    }

    @Test
    @DisplayName("publishing content that is not yours yields 404, not 403, to avoid leaking existence")
    void publishingSomeoneElsesContentIs404() throws Exception {
        UUID unknownId = UUID.randomUUID();
        when(templates.findByIdAndUserId(unknownId, USER_ID)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/content/templates/{id}/publish", unknownId)
                        .header("X-User-Id", USER_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Content not found"));

        verify(outbox, never()).save(any());
    }

    @Test
    @DisplayName("a request without X-User-Id is rejected with 401 problem+json")
    void missingIdentityHeaderIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/content/templates/{id}/publish", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Unauthenticated"));
    }

    @Test
    @DisplayName("creating a template returns 201 with a DRAFT")
    void createReturnsDraft() throws Exception {
        when(templates.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/content/templates")
                        .header("X-User-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Weekly recap", "body": "Hello {{name}}"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.name").value("Weekly recap"));
    }

    @Test
    @DisplayName("a blank name is rejected with 400 problem+json")
    void blankNameIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/content/templates")
                        .header("X-User-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "body": "Hello"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }
}
