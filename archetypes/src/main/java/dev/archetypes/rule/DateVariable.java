package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.Objects;

/**
 * A variable holding a point in time (§12.14).
 *
 * @param name what the variable is called
 * @param value its instant
 */
public record DateVariable(String name, Instant value) implements Variable {

    public DateVariable {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(value, "value");
    }
}
