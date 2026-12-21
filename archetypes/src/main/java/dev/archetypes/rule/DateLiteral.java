package dev.archetypes.rule;

import java.time.Instant;
import java.util.Objects;

/**
 * A fixed point in time in a rule.
 *
 * @param value the instant
 */
public record DateLiteral(Instant value) implements Literal {

    public DateLiteral {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public DateVariable asVariable() {
        return new DateVariable(value.toString(), value);
    }
}
