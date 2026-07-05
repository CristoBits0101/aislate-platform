package com.aislate.content.shared;

import java.util.UUID;

/**
 * Thrown when content does not exist <em>or</em> is not owned by the caller.
 * Both cases deliberately map to the same 404 so the API never reveals
 * whether somebody else's content id exists (returning 403 would leak
 * existence). Same policy as the rest of the monorepo.
 */
public class ContentNotFoundException extends RuntimeException {

    public ContentNotFoundException(String kind, UUID id) {
        super("%s %s not found".formatted(kind, id));
    }
}
