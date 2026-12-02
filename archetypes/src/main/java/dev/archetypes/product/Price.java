package dev.archetypes.product;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.time.Instant;
import java.util.Objects;

/**
 * A price a product type offers, for a period and to whoever meets its preconditions (§7.22).
 *
 * <p>Overrides of the preconditions (§7.22.2) travel in the {@link RuleContext} or the {@link RuleSet}, as the Rule
 * archetype defines them, so {@link #isValid} takes no separate override.
 *
 * @param amount what it costs
 * @param validity when the price applies
 * @param preconditions who may have it; nullable, meaning anyone
 */
public record Price(Money amount, ValidityPeriod validity, RuleSet preconditions) implements SalePrice {

    public Price {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(validity, "validity");
    }

    /** A price that always applies, to anyone. */
    public Price(Money amount) {
        this(amount, ValidityPeriod.ALWAYS, null);
    }

    /**
     * Whether the price applies at {@code at} in the situation {@code context}. The preconditions are evaluated even
     * outside the validity period, so a missing fact is reported whatever the date.
     *
     * @throws java.util.NoSuchElementException if the preconditions need a fact the context lacks
     */
    public boolean isValid(RuleContext context, Instant at) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(at, "at");
        boolean preconditionsHold = preconditions == null || preconditions.evaluate(context).value();
        return validity.contains(at) && preconditionsHold;
    }
}
