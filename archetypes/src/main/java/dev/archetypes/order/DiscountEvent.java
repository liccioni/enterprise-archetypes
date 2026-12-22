package dev.archetypes.order;

import java.util.List;
import java.util.Objects;

/**
 * Records discounts against an open order's total (§9.17). Of all the discount events in the trail, the one with
 * the most recent {@code dateAuthorized} is in force (the later in the trail on a tie), so a new event amends the
 * discounts while the trail keeps their history.
 *
 * @param authorization who authorized it and when; needs a {@code dateAuthorized}, though automated discounts may
 *     have no signatures
 * @param discounts at least one; applied in this order, each to what the last left
 * @param add true to put these discounts in force; false to withdraw every discount while this event is in force,
 *     its list only recording what was withdrawn (to keep some, grant them again in a new event)
 */
public record DiscountEvent(Authorization authorization, List<Discount> discounts, boolean add) implements OrderEvent {

    public DiscountEvent {
        Objects.requireNonNull(authorization, "authorization");
        discounts = List.copyOf(Objects.requireNonNull(discounts, "discounts"));
        if (discounts.isEmpty()) {
            throw new IllegalArgumentException("§9.17 a discount event records at least one discount");
        }
        if (authorization.dateAuthorized() == null) {
            throw new IllegalArgumentException(
                    "§9.17 a discount event needs a dateAuthorized, which decides the one in force");
        }
    }
}
