package dev.archetypes.order;

import dev.archetypes.money.Money;

/**
 * A reduction of an order's total price (§9.17), recorded on the order by a {@link DiscountEvent}.
 *
 * <p>The book's {@code calculateDiscountedPrice(Price)} becomes {@link #apply(Money)}: the discount works on the
 * order's total, which is money; a ch 7 {@code Price} is a catalog price with its own validity and rules.
 */
public sealed interface Discount permits MonetaryDiscount, PercentageDiscount {

    /** Why the discount is given, e.g. "trade customer". */
    String reason();

    /** {@code total} less this discount; never below zero. */
    Money apply(Money total);
}
