package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;

/**
 * A step of a rule that stands for the proposition of this name in the context (§12.16).
 *
 * @param name the proposition's name
 */
public record PropositionName(String name) implements RuleTerm {

    public PropositionName {
        Preconditions.requireNonBlank(name, "name");
    }
}
