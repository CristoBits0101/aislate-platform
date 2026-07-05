package com.aislate.learning.domain.exception;

/** Raised when a review quality grade is outside the SM-2 range [0, 5]. */
public class InvalidQualityException extends DomainException {

    public InvalidQualityException(int quality) {
        super("Review quality must be between 0 and 5 but was " + quality);
    }
}
