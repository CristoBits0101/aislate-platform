package com.aislate.content.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Table-driven test of the State pattern: every (state, action) pair is
 * listed once, either with its expected next state or as an illegal move.
 */
class ContentStatusTest {

    @ParameterizedTest(name = "{0}.{1}() -> {2}")
    @DisplayName("valid transitions move to the next state")
    @CsvSource({
            "DRAFT,     publish, PUBLISHED",
            "PUBLISHED, archive, ARCHIVED",
    })
    void validTransitions(ContentStatus from, String action, ContentStatus expected) {
        assertThat(apply(from, action)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}.{1}() is rejected")
    @DisplayName("invalid transitions throw InvalidTransitionException")
    @CsvSource({
            "DRAFT,     archive",  // a draft must be published before archiving
            "PUBLISHED, publish",  // publishing twice is a conflict
            "ARCHIVED,  publish",  // archived is terminal
            "ARCHIVED,  archive",  // archived is terminal
    })
    void invalidTransitions(ContentStatus from, String action) {
        assertThatThrownBy(() -> apply(from, action))
                .isInstanceOf(InvalidTransitionException.class)
                .satisfies(e -> {
                    InvalidTransitionException ex = (InvalidTransitionException) e;
                    assertThat(ex.currentStatus()).isEqualTo(from);
                    assertThat(ex.action()).isEqualTo(action);
                });
    }

    @ParameterizedTest(name = "{0} editable={1}")
    @DisplayName("only DRAFT is editable")
    @CsvSource({
            "DRAFT,     true",
            "PUBLISHED, false",
            "ARCHIVED,  false",
    })
    void editability(ContentStatus status, boolean editable) {
        assertThat(status.isEditable()).isEqualTo(editable);
        if (editable) {
            status.requireEditable(); // must not throw
        } else {
            assertThatThrownBy(status::requireEditable)
                    .isInstanceOf(InvalidTransitionException.class);
        }
    }

    private static ContentStatus apply(ContentStatus from, String action) {
        return switch (action) {
            case "publish" -> from.publish();
            case "archive" -> from.archive();
            default -> throw new IllegalArgumentException("Unknown action in test table: " + action);
        };
    }
}
