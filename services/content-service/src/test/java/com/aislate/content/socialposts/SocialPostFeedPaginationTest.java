package com.aislate.content.socialposts;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

/**
 * Persistence test of keyset pagination against H2 (PostgreSQL mode), with
 * the schema created by the production Flyway migration. No Docker.
 *
 * <p>The invariant under test is the one OFFSET pagination cannot give:
 * walking the feed page by page yields every published post exactly once —
 * no repeats, no gaps — including across ties on {@code created_at} where
 * the {@code id} column breaks the tie.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class SocialPostFeedPaginationTest {

    private static final UUID AUTHOR = UUID.randomUUID();
    private static final Instant BASE = Instant.parse("2026-07-04T10:00:00Z");

    @Autowired
    private SocialPostRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private GetFeed.Handler feed;

    @BeforeEach
    void setUp() {
        feed = new GetFeed.Handler(repository);
    }

    @Test
    @DisplayName("walking the feed page by page yields each published post exactly once, in order")
    void pagesDoNotRepeatOrSkip() {
        // 5 published posts; two share the same created_at to exercise the id tie-break.
        persistPublished("post-1", BASE.plusSeconds(40));
        persistPublished("post-2", BASE.plusSeconds(30));
        persistPublished("tie-a", BASE.plusSeconds(20));
        persistPublished("tie-b", BASE.plusSeconds(20));
        persistPublished("post-5", BASE.plusSeconds(10));
        persistDraft("invisible-draft", BASE.plusSeconds(50));
        entityManager.flush();
        entityManager.clear();

        GetFeed.Result page1 = feed.handle(2, null);
        assertThat(page1.items()).hasSize(2);
        assertThat(page1.nextCursor()).isNotNull();

        GetFeed.Result page2 = feed.handle(2, page1.nextCursor());
        assertThat(page2.items()).hasSize(2);
        assertThat(page2.nextCursor()).isNotNull();

        GetFeed.Result page3 = feed.handle(2, page2.nextCursor());
        assertThat(page3.items()).hasSize(1);
        assertThat(page3.nextCursor()).as("last page has no next cursor").isNull();

        List<SocialPostResponse> walked = new ArrayList<>();
        walked.addAll(page1.items());
        walked.addAll(page2.items());
        walked.addAll(page3.items());

        // No repeats, no gaps: exactly the 5 published posts, each once.
        Set<UUID> distinctIds = new HashSet<>(walked.stream().map(SocialPostResponse::id).toList());
        assertThat(distinctIds).hasSize(5);
        assertThat(walked.stream().map(SocialPostResponse::body))
                .containsExactlyInAnyOrder("post-1", "post-2", "tie-a", "tie-b", "post-5");
        assertThat(walked.stream().map(SocialPostResponse::body)).doesNotContain("invisible-draft");

        // Global ordering holds across page boundaries: (createdAt, id) strictly descending.
        for (int i = 1; i < walked.size(); i++) {
            SocialPostResponse prev = walked.get(i - 1);
            SocialPostResponse curr = walked.get(i);
            boolean strictlyDescending = curr.createdAt().isBefore(prev.createdAt())
                    || (curr.createdAt().equals(prev.createdAt()) && !curr.id().equals(prev.id()));
            assertThat(strictlyDescending)
                    .as("item %d must sort strictly after item %d", i, i - 1)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("a page smaller than the remaining rows still reports a next cursor")
    void reportsNextCursorOnlyWhenMoreRowsExist() {
        persistPublished("one", BASE.plusSeconds(2));
        persistPublished("two", BASE.plusSeconds(1));
        entityManager.flush();
        entityManager.clear();

        GetFeed.Result exact = feed.handle(2, null);
        assertThat(exact.items()).hasSize(2);
        assertThat(exact.nextCursor()).as("no phantom next page when the feed is exhausted").isNull();

        GetFeed.Result partial = feed.handle(1, null);
        assertThat(partial.items()).hasSize(1);
        assertThat(partial.nextCursor()).isNotNull();
    }

    @Test
    @DisplayName("an empty feed returns an empty page and no cursor")
    void emptyFeed() {
        GetFeed.Result result = feed.handle(10, null);
        assertThat(result.items()).isEmpty();
        assertThat(result.nextCursor()).isNull();
    }

    private void persistPublished(String body, Instant createdAt) {
        SocialPost post = SocialPost.draft(AUTHOR, body, createdAt);
        post.publish(createdAt);
        repository.save(post);
    }

    private void persistDraft(String body, Instant createdAt) {
        repository.save(SocialPost.draft(AUTHOR, body, createdAt));
    }
}
