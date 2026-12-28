package dev.archetypes.example.spring.product;

import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.product.MeasuredProductType;
import dev.archetypes.product.ProductType;
import dev.archetypes.quantity.Unit;
import java.util.Collection;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Which product types are sold by measure (Phase 18b, §7.24), kept beside the catalog: a type without a measure is
 * counted in items, as before.
 */
@Component
@Transactional
public class ProductMeasures {

    private final ProductMeasureRepository measures;
    private final UnitRegistry units;

    ProductMeasures(ProductMeasureRepository measures, UnitRegistry units) {
        this.measures = measures;
        this.units = units;
    }

    /** {@code type} as a measured product type, if it is sold by measure. */
    @Transactional(readOnly = true)
    public Optional<MeasuredProductType> of(ProductType type) {
        return measures.findById(type.id().identifier()).map(row -> new MeasuredProductType(type,
                units.unit(row.preferredUnit), row.units.stream().map(units::unit).collect(Collectors.toSet())));
    }

    /** Sells {@code type} by {@code preferred}, and also in {@code others}. */
    public MeasuredProductType save(ProductType type, Unit preferred, Collection<Unit> others) {
        MeasuredProductType measured = new MeasuredProductType(type, preferred, java.util.Set.copyOf(others));
        measures.save(new ProductMeasureEntity(type.id().identifier(), units.referenceOf(preferred),
                others.stream().map(units::referenceOf).collect(Collectors.toCollection(java.util.LinkedHashSet::new))));
        return measured;
    }
}
