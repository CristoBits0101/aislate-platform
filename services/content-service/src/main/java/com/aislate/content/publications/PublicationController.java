package com.aislate.content.publications;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * HTTP edge of the publications slice. Identity arrives as {@code X-User-Id},
 * set by the gateway after JWT validation.
 */
@RestController
@RequestMapping("/api/content/publications")
public class PublicationController {

    private final CreatePublication.Handler createPublication;
    private final GetPublication.Handler getPublication;
    private final PublishPublication.Handler publishPublication;
    private final ArchivePublication.Handler archivePublication;

    public PublicationController(
            CreatePublication.Handler createPublication,
            GetPublication.Handler getPublication,
            PublishPublication.Handler publishPublication,
            ArchivePublication.Handler archivePublication) {
        this.createPublication = createPublication;
        this.getPublication = getPublication;
        this.publishPublication = publishPublication;
        this.archivePublication = archivePublication;
    }

    public record CreatePublicationRequest(
            @NotBlank @Size(max = 300) String title,
            @NotBlank String body) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PublicationResponse create(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody CreatePublicationRequest request) {
        return createPublication.handle(new CreatePublication.Command(userId, request.title(), request.body()));
    }

    @GetMapping("/{id}")
    public PublicationResponse get(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return getPublication.handle(userId, id);
    }

    @PostMapping("/{id}/publish")
    public PublicationResponse publish(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return publishPublication.handle(userId, id);
    }

    @PostMapping("/{id}/archive")
    public PublicationResponse archive(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return archivePublication.handle(userId, id);
    }
}
