package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A variable holding a number (§12.14). Numbers compare by value, so {@code 18} equals {@code 18.00}.
 *
 * @param name what the variable is called
 * @param value its number
 */
public record NumberVariable(String name, BigDecimal value) implements Variable {

    public NumberVariable {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(value, "value");
    }
}
