package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.Objects;

/**
 * An activity a role of some type is expected to carry out (§5.8).
 *
 * <p>Two responsibilities are equal only if every field is, rules included, so a role type redefined with a changed
 * responsibility is a different role type.
 *
 * @param name e.g. {@code "Keep timesheets"}; unique within a role type
 * @param description nullable
 * @param conditionsOfSatisfaction rules that say when the responsibility is fulfilled; null means none, and then it
 *     can't be assessed
 * @param requirementsForResponsibility rules a party must meet before it is given the responsibility, checked
 *     against its capabilities (§5.9); null means none
 */
public record Responsibility(
        String name,
        String description,
        RuleSet conditionsOfSatisfaction,
        RuleSet requirementsForResponsibility) {

    public Responsibility {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
    }

    /** A responsibility with no conditions of satisfaction and no requirements. */
    public Responsibility(String name, String description) {
        this(name, description, null, null);
    }

    /**
     * Whether {@code outcome} fulfils this responsibility, by its conditions of satisfaction (§5.8).
     *
     * @throws IllegalStateException if it has no conditions of satisfaction, so it can't be assessed
     * @throws dev.archetypes.rule.MissingFactException if a condition names a fact {@code outcome} lacks
     */
    public boolean isSatisfiedBy(RuleContext outcome) {
        Objects.requireNonNull(outcome, "outcome");
        if (conditionsOfSatisfaction == null) {
            throw new IllegalStateException(
                    "responsibility " + name + " has no conditions of satisfaction, so it can't be assessed");
        }
        return conditionsOfSatisfaction.evaluate(outcome).value();
    }
}
