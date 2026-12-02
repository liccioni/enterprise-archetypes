package dev.archetypes.quantity;

import java.util.Objects;

/**
 * One base unit raised to a power within a derived unit, e.g. s^-1 (§10.8).
 *
 * <p>The book lets a term hold any unit; here it holds a base unit, so every derived unit has one flat form.
 *
 * @param unit the base unit
 * @param power non-zero
 */
public record DerivedUnitTerm(BaseUnit unit, int power) {

    public DerivedUnitTerm {
        Objects.requireNonNull(unit, "unit");
        if (power == 0) {
            throw new IllegalArgumentException("power must not be zero");
        }
    }

    String render(String unitText) {
        return power == 1 ? unitText : unitText + "^" + power;
    }
}
