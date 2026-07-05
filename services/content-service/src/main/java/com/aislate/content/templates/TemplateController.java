package com.aislate.content.templates;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * HTTP edge of the templates slice. The caller identity arrives as the
 * {@code X-User-Id} header, set by the gateway after validating the JWT;
 * this service trusts it and never parses tokens itself.
 */
@RestController
@RequestMapping("/api/content/templates")
public class TemplateController {

    private final CreateTemplate.Handler createTemplate;
    private final ListMyTemplates.Handler listMyTemplates;
    private final UpdateTemplate.Handler updateTemplate;
    private final PublishTemplate.Handler publishTemplate;
    private final ArchiveTemplate.Handler archiveTemplate;

    public TemplateController(
            CreateTemplate.Handler createTemplate,
            ListMyTemplates.Handler listMyTemplates,
            UpdateTemplate.Handler updateTemplate,
            PublishTemplate.Handler publishTemplate,
            ArchiveTemplate.Handler archiveTemplate) {
        this.createTemplate = createTemplate;
        this.listMyTemplates = listMyTemplates;
        this.updateTemplate = updateTemplate;
        this.publishTemplate = publishTemplate;
        this.archiveTemplate = archiveTemplate;
    }

    public record TemplateRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank String body) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateResponse create(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody TemplateRequest request) {
        return createTemplate.handle(new CreateTemplate.Command(userId, request.name(), request.body()));
    }

    /** {@code userId=me} is the only supported filter: callers can only list their own templates. */
    @GetMapping
    public List<TemplateResponse> listMine(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(name = "userId", defaultValue = "me") String userIdFilter) {
        if (!"me".equals(userIdFilter)) {
            throw new IllegalArgumentException("Only 'userId=me' is supported");
        }
        return listMyTemplates.handle(userId);
    }

    @PutMapping("/{id}")
    public TemplateResponse update(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id,
            @Valid @RequestBody TemplateRequest request) {
        return updateTemplate.handle(new UpdateTemplate.Command(userId, id, request.name(), request.body()));
    }

    @PostMapping("/{id}/publish")
    public TemplateResponse publish(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return publishTemplate.handle(userId, id);
    }

    @PostMapping("/{id}/archive")
    public TemplateResponse archive(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return archiveTemplate.handle(userId, id);
    }
}
