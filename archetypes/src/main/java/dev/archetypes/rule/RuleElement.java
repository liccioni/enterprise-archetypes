package dev.archetypes.rule;

/**
 * A named fact a {@link RuleContext} holds and a {@link Rule} is evaluated against (§12.11).
 *
 * <p>The book's RuleElement also covers operators and has a {@code getType()}; here operators are
 * {@link RuleTerm}s of a rule only, and the sealed type replaces {@code getType()}.
 */
public sealed interface RuleElement permits Proposition, Variable {

    /** The fact's name, which a rule uses to look it up. */
    String name();
}
