package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * The prevailing rate for one category of sales tax (§9.9, Table 9.8), e.g. UK VAT's standard rate of 17.5%.
 *
 * <p>Zero-rated and exempt goods both pay nothing but are separate categories, since only zero-rated sales count
 * towards taxable turnover.
 *
 * @param taxationType the category, e.g. {@code standardRate} or {@code exempt}
 * @param taxationRate a percentage, not negative
 */
public record SalesTaxPolicy(String taxationType, BigDecimal taxationRate) {

    public SalesTaxPolicy {
        Preconditions.requireNonBlank(taxationType, "taxationType");
        Objects.requireNonNull(taxationRate, "taxationRate");
        if (taxationRate.signum() < 0) {
            throw new IllegalArgumentException("§9.9 a taxation rate must not be negative: "
                    + taxationRate.toPlainString());
        }
    }
}
