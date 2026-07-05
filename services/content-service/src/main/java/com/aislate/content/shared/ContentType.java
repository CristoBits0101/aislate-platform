package com.aislate.content.shared;

/**
 * Discriminator carried in the {@code content.published.v1} event payload,
 * as defined in {@code contracts/events/content.published.v1.schema.json}.
 */
public enum ContentType {
    TEMPLATE,
    PUBLICATION,
    SOCIAL_POST
}
