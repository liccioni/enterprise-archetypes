package dev.archetypes.quantity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * A combination of base units raised to powers, e.g. m·s^-1 for speed (§10.8).
 *
 * <p>Always in canonical form: one term per base unit, sorted by unit name (then symbol, definition, system), never {@link Units#ONE}, and never a
 * lone base unit to the power 1. {@link #of} builds the canonical unit from any list of terms. Name and symbol are
 * spelled out from the terms; the definition is {@code null}.
 *
 * @param terms in canonical form, in any order
 */
public record DerivedUnit(List<DerivedUnitTerm> terms) implements Unit {

    // Ties on name are broken by the other fields, so different units sharing a name still have one order.
    private static final Comparator<String> NULLS_FIRST = Comparator.nullsFirst(Comparator.naturalOrder());
    private static final Comparator<DerivedUnitTerm> BY_UNIT_NAME = Comparator
            .comparing((DerivedUnitTerm term) -> term.unit().name())
            .thenComparing(term -> term.unit().symbol(), NULLS_FIRST)
            .thenComparing(term -> term.unit().definition(), NULLS_FIRST)
            .thenComparing(term -> term.unit().systemOfUnits() == null ? null
                    : term.unit().systemOfUnits().nameOfSystem() + "/"
                            + term.unit().systemOfUnits().nameOfStandardizationBody(), NULLS_FIRST);

    public DerivedUnit {
        Objects.requireNonNull(terms, "terms");
        List<DerivedUnitTerm> sorted = new ArrayList<>(terms);
        sorted.sort(BY_UNIT_NAME);
        terms = List.copyOf(sorted);
        if (terms.isEmpty()) {
            throw new IllegalArgumentException("a derived unit needs at least one term; use Units.ONE");
        }
        if (terms.size() == 1 && terms.getFirst().power() == 1) {
            throw new IllegalArgumentException("a single term to the power 1 is its base unit; use DerivedUnit.of");
        }
        var seen = new HashSet<BaseUnit>();
        for (DerivedUnitTerm term : terms) {
            if (term.unit().equals(Units.ONE)) {
                throw new IllegalArgumentException("Units.ONE is never a term; use DerivedUnit.of");
            }
            if (!seen.add(term.unit())) {
                throw new IllegalArgumentException("base unit appears twice: " + term.unit().name());
            }
        }
    }

    /**
     * The canonical unit for these terms: merges terms on the same base unit, drops zero powers and {@link Units#ONE},
     * and returns {@code ONE} if nothing is left or the base unit itself if one term to the power 1 is left.
     */
    public static Unit of(List<DerivedUnitTerm> terms) {
        Map<BaseUnit, Integer> powers = new LinkedHashMap<>();
        for (DerivedUnitTerm term : terms) {
            if (!term.unit().equals(Units.ONE)) {
                powers.merge(term.unit(), term.power(), Integer::sum);
            }
        }
        List<DerivedUnitTerm> merged = new ArrayList<>();
        powers.forEach((unit, power) -> {
            if (power != 0) {
                merged.add(new DerivedUnitTerm(unit, power));
            }
        });
        if (merged.isEmpty()) {
            return Units.ONE;
        }
        if (merged.size() == 1 && merged.getFirst().power() == 1) {
            return merged.getFirst().unit();
        }
        return new DerivedUnit(merged);
    }

    @Override
    public String name() {
        return spell(BaseUnit::name);
    }

    /** The terms' symbols joined, or {@code null} if any base unit has no symbol. */
    @Override
    public String symbol() {
        return terms.stream().allMatch(term -> term.unit().symbol() != null) ? spell(BaseUnit::symbol) : null;
    }

    @Override
    public String definition() {
        return null;
    }

    /** The system shared by every term's base unit, or {@code null} if they don't share one. */
    @Override
    public SystemOfUnits systemOfUnits() {
        SystemOfUnits first = terms.getFirst().unit().systemOfUnits();
        return terms.stream().allMatch(term -> Objects.equals(term.unit().systemOfUnits(), first)) ? first : null;
    }

    private String spell(Function<BaseUnit, String> text) {
        return String.join("·", terms.stream().map(term -> term.render(text.apply(term.unit()))).toList());
    }
}
