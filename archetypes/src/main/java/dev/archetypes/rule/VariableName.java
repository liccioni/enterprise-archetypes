package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;

/**
 * A step of a rule that stands for the variable of this name in the context (§12.16). Whether it is a number or a
 * date is up to the context.
 *
 * @param name the variable's name
 */
public record VariableName(String name) implements RuleTerm {

    public VariableName {
        Preconditions.requireNonBlank(name, "name");
    }
}
