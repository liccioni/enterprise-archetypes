package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A percentage taken off an order's total (§9.17), e.g. 5% off orders of £50 or more.
 *
 * @param percentage more than 0 and at most 100
 * @param reason why it is given
 */
public record PercentageDiscount(BigDecimal percentage, String reason) implements Discount {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public PercentageDiscount {
        Objects.requireNonNull(percentage, "percentage");
        Preconditions.requireNonBlank(reason, "reason");
        if (percentage.signum() <= 0 || percentage.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("§9.17 a percentage discount must be more than 0 and at most 100: "
                    + percentage.toPlainString());
        }
    }

    @Override
    public Money apply(Money total) {
        Objects.requireNonNull(total, "total");
        return total.multiply(BigDecimal.ONE.subtract(percentage.movePointLeft(2)));
    }
}
