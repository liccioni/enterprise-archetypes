package dev.archetypes.example.spring.quantity;

import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.DerivedUnit;
import dev.archetypes.quantity.DerivedUnitTerm;
import dev.archetypes.quantity.Unit;
import dev.archetypes.quantity.Units;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The units the app knows (Phase 18b, ch 10): the library's built-ins and the base units added here, by reference. A
 * reference is a base unit's symbol ({@code m}, {@code cm}; the symbol-less man-hour is {@code man-hour} and "one" is
 * {@code 1}) or a derived unit's terms: references to base units with optional integer powers, separated by spaces or
 * {@code *}, with everything after a single {@code /} divided, e.g. {@code kg*m/s^2}.
 */
@Component
@Transactional
public class UnitRegistry {

    static final List<BaseUnit> BUILT_IN = List.of(Units.METER, Units.KILOGRAM, Units.SECOND, Units.AMPERE,
            Units.KELVIN, Units.MOLE, Units.CANDELA, Units.MAN_HOUR, Units.ONE);

    private static final Pattern TERM = Pattern.compile("([^\\s*/^]+)(?:\\^(-?\\d+))?");
    private static final Pattern SYMBOL = Pattern.compile("[^\\s*/^]*[^\\s*/^\\d][^\\s*/^]*");

    private final UnitRepository added;

    UnitRegistry(UnitRepository added) {
        this.added = added;
    }

    /** The built-in units, then the added ones by symbol. */
    @Transactional(readOnly = true)
    public List<BaseUnit> all() {
        return Stream.concat(BUILT_IN.stream(),
                added.findAll().stream().map(UnitEntity::toUnit).sorted(java.util.Comparator.comparing(BaseUnit::symbol)))
                .toList();
    }

    /**
     * The unit {@code reference} names.
     *
     * @throws IllegalArgumentException naming the bad part if it is malformed or names no unit
     */
    @Transactional(readOnly = true)
    public Unit unit(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("a unit is required");
        }
        String[] sides = reference.split("/", -1);
        if (sides.length > 2) {
            throw new IllegalArgumentException("a unit has at most one /: " + reference);
        }
        // "1/s": a lone 1 over something is just the denominator's terms.
        boolean oneOver = sides.length == 2 && sides[0].trim().equals("1");
        List<DerivedUnitTerm> terms = new ArrayList<>(oneOver ? List.of() : terms(sides[0], 1, reference));
        if (sides.length == 2) {
            if (sides[1].isBlank()) {
                throw new IllegalArgumentException("nothing after / in " + reference);
            }
            terms.addAll(terms(sides[1], -1, reference));
        }
        Set<BaseUnit> seen = new HashSet<>();
        for (DerivedUnitTerm term : terms) {
            if (!seen.add(term.unit())) {
                throw new IllegalArgumentException(referenceOf(term.unit()) + " appears twice in " + reference);
            }
        }
        if (terms.size() == 1 && terms.getFirst().power() == 1) {
            return terms.getFirst().unit();
        }
        if (seen.contains(Units.ONE)) {
            throw new IllegalArgumentException("1 can't be a term of a derived unit: " + reference);
        }
        DerivedUnit derived = new DerivedUnit(terms);
        if (referenceOf(derived).length() > MAX_REFERENCE) {
            throw new IllegalArgumentException(
                    "a unit is written in at most " + MAX_REFERENCE + " characters, to be kept: " + reference);
        }
        return derived;
    }

    /** The longest reference a conversion or a product's measure can keep (the columns are varchar(128)). */
    static final int MAX_REFERENCE = 128;

    /** The reference that names {@code unit}, so {@code unit(referenceOf(u))} is {@code u}. */
    public String referenceOf(Unit unit) {
        if (unit instanceof BaseUnit base) {
            if (base.equals(Units.ONE)) {
                return "1";
            }
            return base.symbol() == null ? base.name() : base.symbol();
        }
        return unit.terms().stream()
                .map(term -> referenceOf(term.unit()) + (term.power() == 1 ? "" : "^" + term.power()))
                .collect(Collectors.joining("*"));
    }

    /**
     * Adds a base unit in no system of units.
     *
     * @throws IllegalArgumentException if the name or symbol is missing, already used, or the symbol couldn't be read
     *     back as a reference
     */
    public BaseUnit add(String name, String symbol, String definition) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (symbol == null || !SYMBOL.matcher(symbol).matches()) {
            throw new IllegalArgumentException("a symbol has no spaces, *, / or ^, and isn't a number: " + symbol);
        }
        String trimmed = name.trim();
        // A reference is read as a symbol, so no symbol may copy another unit's name, nor a name another's symbol.
        boolean taken = BUILT_IN.stream().anyMatch(unit -> trimmed.equals(unit.name()) || symbol.equals(unit.name())
                || symbol.equals(referenceOf(unit)) || trimmed.equals(referenceOf(unit)))
                || added.existsById(symbol) || added.existsByName(trimmed)
                || added.existsById(trimmed) || added.existsByName(symbol);
        if (taken) {
            throw new IllegalArgumentException("a unit named " + trimmed + " or with symbol " + symbol + " already exists");
        }
        BaseUnit unit = new BaseUnit(trimmed, symbol, definition == null || definition.isBlank() ? null : definition,
                null);
        added.save(new UnitEntity(unit));
        return unit;
    }

    private List<DerivedUnitTerm> terms(String side, int sign, String reference) {
        List<DerivedUnitTerm> terms = new ArrayList<>();
        if (side.isBlank()) {
            throw new IllegalArgumentException("a unit is required: " + reference);
        }
        for (String token : side.trim().split("[\\s*]+", -1)) {
            if (token.isEmpty()) {
                throw new IllegalArgumentException("a * needs a unit on both sides: " + reference);
            }
            Matcher term = TERM.matcher(token);
            if (!term.matches()) {
                throw new IllegalArgumentException("can't read " + token + " in " + reference);
            }
            int power = term.group(2) == null ? 1 : power(term.group(2), token);
            if (power == 0) {
                throw new IllegalArgumentException(token + ": a power can't be zero");
            }
            terms.add(new DerivedUnitTerm(base(term.group(1)), sign * power));
        }
        return terms;
    }

    /** The largest power a term may have either way, so powers stay readable and never overflow. */
    static final int MAX_POWER = 99;

    private static int power(String digits, String token) {
        BigInteger power = new BigInteger(digits);
        if (power.abs().compareTo(BigInteger.valueOf(MAX_POWER)) > 0) {
            throw new IllegalArgumentException(token + ": a power is between -" + MAX_POWER + " and " + MAX_POWER);
        }
        return power.intValueExact();
    }

    private BaseUnit base(String symbol) {
        for (BaseUnit unit : BUILT_IN) {
            if (symbol.equals(referenceOf(unit))) {
                return unit;
            }
        }
        return added.findById(symbol).map(UnitEntity::toUnit)
                .orElseThrow(() -> new IllegalArgumentException("no unit " + symbol));
    }
}
