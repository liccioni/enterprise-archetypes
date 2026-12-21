package dev.archetypes.rule;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A fixed number in a rule. It compares by value, so {@code 10} compares equal to a context's {@code 10.00}, though
 * as records {@code 10} and {@code 10.00} are different literals.
 *
 * @param value the number
 */
public record NumberLiteral(BigDecimal value) implements Literal {

    public NumberLiteral {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public NumberVariable asVariable() {
        return new NumberVariable(value.toPlainString(), value);
    }
}
