package dev.archetypes.example.spring.quantity;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.StandardConversion;
import dev.archetypes.quantity.Unit;
import dev.archetypes.quantity.UnitConverter;
import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The standard conversions the app keeps (Phase 18b, §10.6), and the library's {@link UnitConverter} over them. As in
 * the library, a quantity converts only along a conversion given for its pair: nothing is chained or inverted.
 */
@Component
@Transactional
public class JpaUnitConverter {

    private final UnitConversionRepository rows;
    private final UnitRegistry units;

    JpaUnitConverter(UnitConversionRepository rows, UnitRegistry units) {
        this.rows = rows;
        this.units = units;
    }

    /** The stored conversions, oldest first. */
    @Transactional(readOnly = true)
    public List<StandardConversion> conversions() {
        return rows.findAll().stream()
                .map(row -> new StandardConversion(units.unit(row.source), units.unit(row.target),
                        Decimals.read(row.factor)))
                .toList();
    }

    /**
     * The library's converter over the stored conversions.
     *
     * @throws NoSuchElementException if none is stored, since the library's converter needs one
     */
    @Transactional(readOnly = true)
    public UnitConverter converter() {
        List<StandardConversion> all = conversions();
        if (all.isEmpty()) {
            throw new NoSuchElementException("no unit conversions are kept");
        }
        return new UnitConverter(all);
    }

    /**
     * {@code quantity} in {@code target}, or {@code quantity} itself if it is already in it.
     *
     * @throws NoSuchElementException if no conversion goes from its unit to {@code target}
     */
    @Transactional(readOnly = true)
    public Quantity convert(Quantity quantity, Unit target) {
        Objects.requireNonNull(quantity, "quantity");
        if (quantity.metric().equals(target)) {
            return quantity;
        }
        return converter().convert(quantity, target);
    }

    /**
     * Keeps a conversion.
     *
     * @throws IllegalArgumentException if the pair already has one, the units are the same, or the factor isn't
     *     positive or can't be stored exactly
     */
    public StandardConversion add(Unit source, Unit target, BigDecimal factor) {
        StandardConversion conversion = new StandardConversion(source, target, factor);
        Decimals.storable(factor, "a factor");
        String from = units.referenceOf(source);
        String to = units.referenceOf(target);
        if (rows.existsBySourceAndTarget(from, to)) {
            throw new IllegalArgumentException("two conversions from " + source.name() + " to " + target.name());
        }
        rows.save(new UnitConversionEntity(from, to, factor));
        return conversion;
    }
}
