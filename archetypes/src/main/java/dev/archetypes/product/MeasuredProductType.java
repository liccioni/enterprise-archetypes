package dev.archetypes.product;

import dev.archetypes.money.CostPerUnit;
import dev.archetypes.quantity.Unit;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * A product type sold as a measure rather than as units, e.g. flooring by the square metre (§7.24, Figure 7.23).
 *
 * <p>In the book this is a subclass of ProductType; here it wraps one, since product types are records. Its catalog
 * prices are read as the cost of one preferred unit.
 *
 * @param type the product type being measured
 * @param preferredMetric the metric quantities of it are priced in
 * @param possibleMetrics the metrics it may be measured in; the preferred metric is added if left out
 */
public record MeasuredProductType(ProductType type, Unit preferredMetric, Set<Unit> possibleMetrics) {

    public MeasuredProductType {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(preferredMetric, "preferredMetric");
        Set<Unit> metrics = new HashSet<>(Objects.requireNonNull(possibleMetrics, "possibleMetrics"));
        metrics.forEach(metric -> Objects.requireNonNull(metric, "possibleMetrics"));
        metrics.add(preferredMetric);
        possibleMetrics = Set.copyOf(metrics);
    }

    /**
     * What one preferred unit costs at {@code price}.
     *
     * @throws IllegalArgumentException (§7.24) if the type doesn't offer {@code price}
     */
    public CostPerUnit costPerUnit(Price price) {
        Objects.requireNonNull(price, "price");
        if (!type.prices().contains(price)) {
            throw new IllegalArgumentException(
                    "§7.24 product type " + type.id().identifier() + " doesn't offer that price");
        }
        return new CostPerUnit(price.amount(), preferredMetric);
    }
}
