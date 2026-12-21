package dev.archetypes.money;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.quantity.Unit;
import java.util.Objects;

/**
 * What one unit of something costs, e.g. £18.37 per man-hour or €4 per kilogram: money divided by a non-monetary
 * quantity (Table 11.5).
 *
 * <p>In the book the result is a Quantity whose metric is the currency per the unit. Here Money isn't a Quantity and
 * a currency isn't a {@link Unit}, so the cost of one unit and the unit are kept side by side. Two costs are
 * {@code equals} when their money is (by value, not scale) and their units are.
 *
 * @param cost the cost of one {@code unit}
 * @param unit the unit it is the cost of
 */
public record CostPerUnit(Money cost, Unit unit) {

    public CostPerUnit {
        Objects.requireNonNull(cost, "cost");
        Objects.requireNonNull(unit, "unit");
    }

    /**
     * What {@code quantity} costs at this rate. Convert it to this unit first (with a
     * {@link dev.archetypes.quantity.UnitConverter}) if it is measured in another.
     *
     * @throws IllegalArgumentException (Table 11.5) if {@code quantity} isn't measured in this unit
     */
    public Money costOf(Quantity quantity) {
        Objects.requireNonNull(quantity, "quantity");
        if (!unit.equals(quantity.metric())) {
            throw new IllegalArgumentException("Table 11.5 a cost per " + label(unit) + " can't price a quantity in "
                    + label(quantity.metric()));
        }
        return cost.multiply(quantity.amount());
    }

    /** Rounds the cost of one unit, as for any money (§11.7.3). */
    public CostPerUnit round(RoundingPolicy policy) {
        return new CostPerUnit(cost.round(policy), unit);
    }

    private static String label(Unit unit) {
        return unit.symbol() != null ? unit.symbol() : unit.name();
    }
}
