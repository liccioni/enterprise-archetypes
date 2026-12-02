package dev.archetypes.quantity;

import java.util.ArrayList;
import java.util.List;

/**
 * A metric that may belong to a system of units (§10.6): either a {@link BaseUnit} or a {@link DerivedUnit}.
 */
public sealed interface Unit extends Metric permits BaseUnit, DerivedUnit {

    /** The system this unit belongs to, or {@code null} for a non-standard unit such as the man-hour (§10.9). */
    SystemOfUnits systemOfUnits();

    /** This unit as base units raised to powers; empty for the dimensionless {@link Units#ONE}. */
    List<DerivedUnitTerm> terms();

    /** The unit of a product of quantities in this unit and {@code other} (Table 10.5). */
    default Unit times(Unit other) {
        List<DerivedUnitTerm> terms = new ArrayList<>(terms());
        terms.addAll(other.terms());
        return DerivedUnit.of(terms);
    }

    /** The unit of a quotient of quantities in this unit by {@code other} (Table 10.5). */
    default Unit per(Unit other) {
        List<DerivedUnitTerm> terms = new ArrayList<>(terms());
        other.terms().forEach(term -> terms.add(new DerivedUnitTerm(term.unit(), -term.power())));
        return DerivedUnit.of(terms);
    }
}
