package dev.archetypes.product;

import dev.archetypes.money.Money;
import java.util.Objects;

/**
 * The prices a customer will consider, both ends inclusive, for searching a catalog (§7.11).
 *
 * <p>The book passes the ends to the finder as two Money arguments; this record checks them once.
 *
 * @param minimum the lowest acceptable price
 * @param maximum the highest; in the same currency as {@code minimum}, and not below it
 */
public record PriceRange(Money minimum, Money maximum) {

    public PriceRange {
        Objects.requireNonNull(minimum, "minimum");
        Objects.requireNonNull(maximum, "maximum");
        if (!minimum.currency().equals(maximum.currency())) {
            throw new IllegalArgumentException("§7.11 a price range needs both ends in one currency");
        }
        if (minimum.greaterThan(maximum)) {
            throw new IllegalArgumentException("§7.11 a price range's minimum exceeds its maximum");
        }
    }

    /** Whether {@code amount} lies in the range. An amount in another currency never does: there's no conversion. */
    public boolean contains(Money amount) {
        Objects.requireNonNull(amount, "amount");
        return amount.currency().equals(minimum.currency())
                && !amount.lessThan(minimum)
                && !amount.greaterThan(maximum);
    }
}
