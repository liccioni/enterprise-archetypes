package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.util.List;
import java.util.Objects;

/**
 * Why a rule set gave its result: one outcome per rule, in the set's order. An overridden rule's outcome holds the
 * override that set it and no explanation, as it was not evaluated (§12.20).
 *
 * @param result what {@link RuleSet#evaluate} gives for the same context
 * @param outcomes one per rule, in the set's order
 */
public record RuleSetExplanation(Proposition result, List<RuleOutcome> outcomes) {

    public RuleSetExplanation {
        Objects.requireNonNull(result, "result");
        outcomes = Lists.copy(outcomes, "outcomes");
    }

    /**
     * What one rule came to.
     *
     * @param ruleName the rule's name
     * @param value its result, after any override
     * @param override the override that set the result, or null if the rule was evaluated
     * @param explanation how the rule was evaluated, or null if it was overridden
     */
    public record RuleOutcome(String ruleName, boolean value, RuleOverride override, RuleExplanation explanation) {

        public RuleOutcome {
            Preconditions.requireNonBlank(ruleName, "ruleName");
            if ((override == null) == (explanation == null)) {
                throw new IllegalArgumentException(
                        "rule " + ruleName + "'s outcome needs either an override or an explanation, not both");
            }
        }
    }
}
