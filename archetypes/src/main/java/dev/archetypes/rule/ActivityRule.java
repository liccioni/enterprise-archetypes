package dev.archetypes.rule;

import java.util.Objects;

/**
 * A rule that runs an activity when it evaluates to true (§12.18, Figure 12.12).
 *
 * <p>The book makes ActivityRule a subclass of Rule; here it wraps one, since {@link Rule} is a record. It is a
 * convenience: the result is exactly the rule's, and the activity runs only when that result is true. Like
 * {@link Rule#evaluate}, it ignores overrides in the context; overrides apply to rules in a {@link RuleSet}
 * (§12.20).
 *
 * @param rule the condition
 * @param activity what to do when the condition holds
 */
public record ActivityRule(Rule rule, Activity activity) {

    public ActivityRule {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(activity, "activity");
    }

    /** The rule's name; the result is named after it. */
    public String name() {
        return rule.name();
    }

    /**
     * Evaluates the rule and, only if it is true, runs the activity once with {@code context} before returning.
     *
     * @return the rule's result, as {@link Rule#evaluate} gives it
     * @throws java.util.NoSuchElementException if the context has no fact a term names; the activity doesn't run
     * @throws IllegalArgumentException if a fact is not the kind the rule expects; the activity doesn't run
     */
    public Proposition evaluate(RuleContext context) {
        Proposition result = rule.evaluate(context);
        if (result.value()) {
            activity.perform(context);
        }
        return result;
    }
}
