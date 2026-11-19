package dev.archetypes.common;

import java.util.Objects;

/**
 * Thrown when an operation would break one of the book's rules that involves more than one object, such as a
 * party playing a role its kind isn't allowed to play.
 *
 * <p>The message starts with the book section the rule comes from, e.g. {@code "§5.7 ..."}.
 */
public class RuleViolationException extends RuntimeException {

    private final String section;

    public RuleViolationException(String section, String message) {
        super(Objects.requireNonNull(section, "section") + " " + Objects.requireNonNull(message, "message"));
        this.section = section;
    }

    /** The book section the broken rule comes from, e.g. {@code "§5.7"}. */
    public String section() {
        return section;
    }
}
