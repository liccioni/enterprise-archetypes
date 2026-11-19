package dev.archetypes.common;

import java.util.Objects;

/** Argument checks shared by the archetypes' constructors. */
public final class Preconditions {

    private Preconditions() {}

    /**
     * Returns {@code value} if it has non-whitespace content.
     *
     * @throws NullPointerException with message {@code field} if {@code value} is null
     * @throws IllegalArgumentException if {@code value} is blank
     */
    public static String requireNonBlank(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    /**
     * Returns {@code value} unless it is non-null and blank, so an optional string is either absent or real.
     *
     * @throws IllegalArgumentException if {@code value} is blank
     */
    public static String requireNullOrNonBlank(String value, String field) {
        if (value != null && value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
