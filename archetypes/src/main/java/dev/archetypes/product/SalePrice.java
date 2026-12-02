package dev.archetypes.product;

import dev.archetypes.money.Money;

/**
 * The price a product instance was sold at: either one its type offers or an arbitrary one (§7.22).
 *
 * <p>The book draws this as an exclusive-or between two associations; a sealed type says the same thing.
 */
public sealed interface SalePrice permits Price, ArbitraryPrice {

    Money amount();
}
