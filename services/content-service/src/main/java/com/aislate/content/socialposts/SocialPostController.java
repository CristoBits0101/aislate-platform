package com.aislate.content.socialposts;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
 * HTTP edge of the socialposts slice. Mutations require the gateway-set
 * {@code X-User-Id} header; the feed is public and needs no identity.
 */
@RestController
@RequestMapping("/api/content/social-posts")
public class SocialPostController {

    private final CreateSocialPost.Handler createSocialPost;
    private final PublishSocialPost.Handler publishSocialPost;
    private final GetFeed.Handler getFeed;

    public SocialPostController(
            CreateSocialPost.Handler createSocialPost,
            PublishSocialPost.Handler publishSocialPost,
            GetFeed.Handler getFeed) {
        this.createSocialPost = createSocialPost;
        this.publishSocialPost = publishSocialPost;
        this.getFeed = getFeed;
    }

    public record CreateSocialPostRequest(
            @NotBlank @Size(max = 500) String body) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SocialPostResponse create(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody CreateSocialPostRequest request) {
        return createSocialPost.handle(new CreateSocialPost.Command(userId, request.body()));
    }

    /** Public feed of published posts, newest first, keyset-paginated. */
    @GetMapping
    public GetFeed.Result feed(
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "before", required = false) String before) {
        return getFeed.handle(limit, before);
    }

    @PostMapping("/{id}/publish")
    public SocialPostResponse publish(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID id) {
        return publishSocialPost.handle(userId, id);
    }
}
