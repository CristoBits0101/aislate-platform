package com.aislate.content.socialposts;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.ContentStatus;

/**
 * Use case: the public feed of PUBLISHED posts, newest first, paginated with
 * an opaque keyset cursor.
 *
 * <p>The cursor encodes the {@code (createdAt, id)} of the last item of the
 * previous page. The handler fetches {@code limit + 1} rows to know whether
 * a next page exists without a COUNT query.
 */
public final class GetFeed {

    public record Result(List<SocialPostResponse> items, String nextCursor) {
    }

    /** Keyset cursor over (createdAt, id); serialized as {@code <iso-instant>_<uuid>}. */
    record Cursor(Instant createdAt, UUID id) {

        static Cursor parse(String raw) {
            int separator = raw.lastIndexOf('_');
            if (separator <= 0 || separator == raw.length() - 1) {
                throw new IllegalArgumentException("Invalid 'before' cursor");
            }
            try {
                return new Cursor(
                        Instant.parse(raw.substring(0, separator)),
                        UUID.fromString(raw.substring(separator + 1)));
            } catch (DateTimeParseException | IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid 'before' cursor");
            }
        }

        static String encode(SocialPost post) {
            return post.createdAt().toString() + "_" + post.id();
        }
    }

    @Service
    public static class Handler {

        static final int DEFAULT_LIMIT = 20;
        static final int MAX_LIMIT = 50;

        private final SocialPostRepository posts;

        public Handler(SocialPostRepository posts) {
            this.posts = posts;
        }

        @Transactional(readOnly = true)
        public Result handle(Integer limit, String before) {
            int pageSize = normalizeLimit(limit);
            // Fetch one extra row: its presence means there is a next page.
            PageRequest probe = PageRequest.of(0, pageSize + 1);

            List<SocialPost> rows;
            if (before == null || before.isBlank()) {
                rows = posts.findFeedPage(ContentStatus.PUBLISHED, probe);
            } else {
                Cursor cursor = Cursor.parse(before);
                rows = posts.findFeedPageBefore(ContentStatus.PUBLISHED, cursor.createdAt(), cursor.id(), probe);
            }

            boolean hasMore = rows.size() > pageSize;
            List<SocialPost> page = hasMore ? rows.subList(0, pageSize) : rows;
            String nextCursor = hasMore ? Cursor.encode(page.get(page.size() - 1)) : null;

            return new Result(page.stream().map(SocialPostResponse::from).toList(), nextCursor);
        }

        private static int normalizeLimit(Integer limit) {
            if (limit == null) {
                return DEFAULT_LIMIT;
            }
            if (limit < 1) {
                throw new IllegalArgumentException("'limit' must be at least 1");
            }
            return Math.min(limit, MAX_LIMIT);
        }
    }

    private GetFeed() {
    }
}
