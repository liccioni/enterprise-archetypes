package dev.archetypes.rule;

/**
 * One step of a {@link Rule}, in Reverse Polish Notation (§12.16): an operator or the name of a fact.
 *
 * <p>A rule holds names, never values, so the values always come from the {@link RuleContext} it is evaluated
 * against.
 */
public sealed interface RuleTerm permits Operator, PropositionName, VariableName {}
