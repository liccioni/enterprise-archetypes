package dev.archetypes.quantity;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A factor that converts a quantity in one unit to another unit (§10.11): target amount = source amount × factor.
 * Conversions that need an offset, such as Celsius to kelvin, are outside the book's model.
 *
 * @param source the unit converted from
 * @param target the unit converted to; different from {@code source}
 * @param conversionFactor positive
 */
public record StandardConversion(Unit source, Unit target, BigDecimal conversionFactor) {

    public StandardConversion {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(conversionFactor, "conversionFactor");
        if (source.equals(target)) {
            throw new IllegalArgumentException("source and target must differ: " + source.name());
        }
        if (conversionFactor.signum() <= 0) {
            throw new IllegalArgumentException("conversionFactor must be positive");
        }
    }
}
