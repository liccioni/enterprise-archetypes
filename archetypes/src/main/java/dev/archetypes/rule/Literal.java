package dev.archetypes.rule;

/**
 * A step of a rule that stands for a fixed value, e.g. the {@code 10} in "10 or more".
 *
 * <p>An extension: the book's rules take every value from the context (§12.16). A literal is part of the rule's
 * definition, so it is a {@link RuleTerm}, never a fact in a {@link RuleContext}.
 */
public sealed interface Literal extends RuleTerm permits NumberLiteral, DateLiteral {

    /** The literal as a variable named after its value, ready to compare with a context's variables. */
    Variable asVariable();
}
