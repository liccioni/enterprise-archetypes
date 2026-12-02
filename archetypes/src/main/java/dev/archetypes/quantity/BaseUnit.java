package dev.archetypes.quantity;

import dev.archetypes.common.Preconditions;
import java.util.List;

/**
 * A unit not built from other units: the SI base units (§10.7), the man-hour (§10.9), or any unit a host app needs.
 *
 * <p>The book has a subclass per unit (Meter, Kilogram, ManHour, ...); here units are data, and {@link Units} holds
 * the book's ones as constants.
 *
 * @param name e.g. {@code meter}
 * @param symbol nullable, e.g. {@code m}
 * @param definition nullable
 * @param systemOfUnits nullable for a unit outside any standard
 */
public record BaseUnit(String name, String symbol, String definition, SystemOfUnits systemOfUnits) implements Unit {

    public BaseUnit {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(symbol, "symbol");
        Preconditions.requireNullOrNonBlank(definition, "definition");
    }

    @Override
    public List<DerivedUnitTerm> terms() {
        return equals(Units.ONE) ? List.of() : List.of(new DerivedUnitTerm(this, 1));
    }
}
