package dev.archetypes.rule;

import java.util.NoSuchElementException;

/**
 * A rule named a fact the context doesn't have, so it can't be evaluated (§12.17).
 *
 * <p>A {@link NoSuchElementException}, as before it existed, so callers that catch that keep working; the fact's
 * name is kept so a caller can say which fact is missing.
 */
public final class MissingFactException extends NoSuchElementException {

    private final String factName;

    /**
     * @param contextName the context that lacks the fact
     * @param factName the fact the rule named
     */
    public MissingFactException(String contextName, String factName) {
        super("context " + contextName + " has no fact named " + factName);
        this.factName = factName;
    }

    /** The fact the rule named. */
    public String factName() {
        return factName;
    }
}
