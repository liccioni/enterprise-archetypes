package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;

/**
 * A statement that is true or false (§12.13).
 *
 * <p>Combining propositions gives a new one named after its parts in infix, e.g. {@code "(a AND b)"}.
 *
 * @param name what the statement is called
 * @param value whether it holds
 */
public record Proposition(String name, boolean value) implements RuleElement {

    public Proposition {
        Preconditions.requireNonBlank(name, "name");
    }

    public Proposition and(Proposition rhs) {
        return new Proposition(infix(Operator.AND, rhs), value && rhs.value);
    }

    public Proposition or(Proposition rhs) {
        return new Proposition(infix(Operator.OR, rhs), value || rhs.value);
    }

    public Proposition xor(Proposition rhs) {
        return new Proposition(infix(Operator.XOR, rhs), value ^ rhs.value);
    }

    public Proposition not() {
        return new Proposition("NOT " + name, !value);
    }

    private String infix(Operator operator, Proposition rhs) {
        return "(" + name + " " + operator.name() + " " + rhs.name + ")";
    }
}
