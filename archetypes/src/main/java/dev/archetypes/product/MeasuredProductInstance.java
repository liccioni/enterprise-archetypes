package dev.archetypes.product;

import dev.archetypes.money.Money;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.UnitConverter;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * An amount of a measured product to be sold, e.g. 25 m² of oak flooring (§7.24, Figure 7.23).
 *
 * <p>In the book this is a subclass of ProductInstance whose type is a MeasuredProductType; here it wraps the plain
 * instance and holds the measured type alongside it, since both are records.
 *
 * @param type the measured product type it is a quantity of
 * @param instance the product instance, of {@code type}'s product type
 * @param quantity more than zero, in one of {@code type}'s possible metrics
 */
public record MeasuredProductInstance(MeasuredProductType type, ProductInstance instance, Quantity quantity) {

    public MeasuredProductInstance {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(quantity, "quantity");
        ProductIdentifier typeId = type.type().id();
        if (!instance.type().id().equals(typeId)) {
            throw new IllegalArgumentException("§7.24 an instance of " + instance.type().id().identifier()
                    + " isn't of measured product type " + typeId.identifier());
        }
        if (quantity.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("§7.24 a measured product instance needs a quantity more than zero");
        }
        if (!type.possibleMetrics().contains(quantity.metric())) {
            throw new IllegalArgumentException("§7.24 product type " + typeId.identifier() + " can't be measured in "
                    + quantity.metric().name());
        }
    }

    /**
     * What this quantity costs at {@code price}, a catalog price of one preferred unit. A quantity in another metric
     * is converted to the preferred one first. The result is exact and unrounded: round it with
     * {@link Money#round} for display. {@code price} is independent of the instance's agreed sale price.
     *
     * @throws IllegalArgumentException (§7.24) if the type doesn't offer {@code price}
     * @throws java.util.NoSuchElementException if {@code converter} has no conversion to the preferred metric
     */
    public Money cost(Price price, UnitConverter converter) {
        Objects.requireNonNull(converter, "converter");
        return type.costPerUnit(price).costOf(converter.convert(quantity, type.preferredMetric()));
    }
}
