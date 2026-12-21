package dev.archetypes.rule;

/**
 * One step of a {@link Rule}, in Reverse Polish Notation (§12.16): an operator, the name of a fact, or a
 * {@link Literal} value (an extension).
 *
 * <p>A rule holds names and fixed literals, never facts, so the facts always come from the {@link RuleContext}
 * it is evaluated against.
 */
public sealed interface RuleTerm permits Operator, PropositionName, VariableName, Literal {}
