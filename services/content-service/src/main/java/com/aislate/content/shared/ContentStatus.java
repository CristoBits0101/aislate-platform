package com.aislate.content.shared;

/**
 * Content lifecycle state machine, implemented with the State pattern: each
 * enum constant is a concrete state that decides which transitions are legal
 * from it. Callers never inspect the current status and branch; they ask the
 * state to perform the transition and it either returns the next state or
 * throws {@link InvalidTransitionException}.
 *
 * <pre>
 *   DRAFT ──publish()──▶ PUBLISHED ──archive()──▶ ARCHIVED (terminal)
 * </pre>
 *
 * Rules encoded here (and enforced by every slice through this single type):
 * <ul>
 *   <li>DRAFT can be edited and published; it cannot be archived without
 *       being published first.</li>
 *   <li>PUBLISHED is immutable (the body of published content cannot change)
 *       and cannot be published again; it can only be archived.</li>
 *   <li>ARCHIVED is terminal: no edits, no publish, no re-archive.</li>
 * </ul>
 */
public enum ContentStatus {

    DRAFT {
        @Override
        public ContentStatus publish() {
            return PUBLISHED;
        }

        @Override
        public ContentStatus archive() {
            throw new InvalidTransitionException(this, "archive", "a draft must be published before it can be archived");
        }

        @Override
        public boolean isEditable() {
            return true;
        }
    },

    PUBLISHED {
        @Override
        public ContentStatus publish() {
            throw new InvalidTransitionException(this, "publish", "content is already published");
        }

        @Override
        public ContentStatus archive() {
            return ARCHIVED;
        }

        @Override
        public boolean isEditable() {
            return false;
        }
    },

    ARCHIVED {
        @Override
        public ContentStatus publish() {
            throw new InvalidTransitionException(this, "publish", "archived content is read-only");
        }

        @Override
        public ContentStatus archive() {
            throw new InvalidTransitionException(this, "archive", "content is already archived");
        }

        @Override
        public boolean isEditable() {
            return false;
        }
    };

    /** Returns the state after publishing, or throws if publishing is not legal here. */
    public abstract ContentStatus publish();

    /** Returns the state after archiving, or throws if archiving is not legal here. */
    public abstract ContentStatus archive();

    /** Whether the content body may be modified while in this state. */
    public abstract boolean isEditable();

    /** Guard used by edit use cases; centralizes the "only drafts are editable" rule. */
    public void requireEditable() {
        if (!isEditable()) {
            throw new InvalidTransitionException(this, "edit", "only drafts can be edited");
        }
    }
}
