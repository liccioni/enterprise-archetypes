package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A tax levied on an order line or charge line (§9.9).
 *
 * @param taxationType the tax, e.g. {@code VAT}, or the category of it when taken from a {@link SalesTaxPolicies},
 *     e.g. {@code standardRate}
 * @param taxationRate a percentage, not negative, e.g. 17.5
 * @param comment nullable
 */
public record TaxOnLine(String taxationType, BigDecimal taxationRate, String comment) {

    public TaxOnLine {
        Preconditions.requireNonBlank(taxationType, "taxationType");
        Objects.requireNonNull(taxationRate, "taxationRate");
        Preconditions.requireNullOrNonBlank(comment, "comment");
        if (taxationRate.signum() < 0) {
            throw new IllegalArgumentException("taxationRate must not be negative: " + taxationRate);
        }
    }

    /** {@code taxationRate} percent of {@code amount}, unrounded. */
    public Money calculateTax(Money amount) {
        Objects.requireNonNull(amount, "amount");
        return amount.multiply(taxationRate.movePointLeft(2));
    }
}
