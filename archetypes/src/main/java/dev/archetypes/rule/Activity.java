package dev.archetypes.rule;

/**
 * The business activity an {@link ActivityRule} runs when its rule holds (§12.18), e.g. selling a policy once the
 * customer is old enough.
 *
 * <p>The book's {@code activity()} is an abstract operation overridden by subclasses; here it is supplied as a
 * function, and it is handed the context the rule held for so it can act on the same facts.
 */
@FunctionalInterface
public interface Activity {

    /**
     * Performs the activity. Any exception it throws reaches the caller of {@link ActivityRule#evaluate} unchanged.
     *
     * @param context the facts the rule was evaluated against and found true
     */
    void perform(RuleContext context);
}
