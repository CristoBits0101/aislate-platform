package com.aislate.content.shared.messaging;

import java.util.UUID;

/**
 * GDPR erasure extension point. Each vertical slice registers one
 * implementation that deletes its own content for a user; the shared
 * {@link GdprEventHandler} discovers them all through Spring injection.
 *
 * <p>This inverts the dependency: shared code never imports a slice, and a
 * new slice plugs into GDPR erasure just by providing a bean.
 */
public interface UserContentEraser {

    /** Deletes all content owned by the user in this slice, returning the number of rows erased. */
    long eraseFor(UUID userId);
}
