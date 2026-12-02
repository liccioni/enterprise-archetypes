package dev.archetypes.quantity;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Converts quantities between units using a fixed set of {@link StandardConversion}s (§10.11).
 *
 * <p>Only a conversion from the quantity's unit straight to the target is used: no inverting a conversion, no
 * chaining several.
 *
 * @param conversions at least one, with no two for the same source and target
 */
public record UnitConverter(List<StandardConversion> conversions) {

    public UnitConverter {
        Objects.requireNonNull(conversions, "conversions");
        conversions = List.copyOf(conversions);
        if (conversions.isEmpty()) {
            throw new IllegalArgumentException("a unit converter needs at least one conversion");
        }
        var pairs = new HashSet<List<Unit>>();
        for (StandardConversion conversion : conversions) {
            if (!pairs.add(List.of(conversion.source(), conversion.target()))) {
                throw new IllegalArgumentException("two conversions from " + conversion.source().name() + " to "
                        + conversion.target().name());
            }
        }
    }

    /**
     * {@code quantity} in {@code targetUnit}, or {@code quantity} itself if it is already in that unit.
     *
     * @throws NoSuchElementException if no conversion goes from the quantity's unit to {@code targetUnit}
     */
    public Quantity convert(Quantity quantity, Unit targetUnit) {
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(targetUnit, "targetUnit");
        if (quantity.metric().equals(targetUnit)) {
            return quantity;
        }
        return conversions.stream()
                .filter(c -> c.source().equals(quantity.metric()) && c.target().equals(targetUnit))
                .findFirst()
                .map(c -> new Quantity(quantity.amount().multiply(c.conversionFactor()), targetUnit))
                .orElseThrow(() -> new NoSuchElementException(
                        "no conversion from " + quantity.metric().name() + " to " + targetUnit.name()));
    }
}
