package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * An amount of money taken off an order's total (§9.17). A discount larger than the total leaves it at zero.
 *
 * @param amount more than zero, in the order's currency
 * @param reason why it is given
 */
public record MonetaryDiscount(Money amount, String reason) implements Discount {

    public MonetaryDiscount {
        Objects.requireNonNull(amount, "amount");
        Preconditions.requireNonBlank(reason, "reason");
        if (amount.amount().signum() <= 0) {
            throw new IllegalArgumentException("§9.17 a monetary discount must be more than zero: "
                    + amount.amount().toPlainString());
        }
    }

    /** @throws IllegalArgumentException (§11.7.1) if {@code total} is in another currency */
    @Override
    public Money apply(Money total) {
        Objects.requireNonNull(total, "total");
        Money discounted = total.subtract(amount);
        return discounted.amount().signum() < 0 ? new Money(BigDecimal.ZERO, total.currency()) : discounted;
    }
}
