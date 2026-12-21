package dev.archetypes.money;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;

/**
 * An amount of a currency (§11.4).
 *
 * <p>In the book Money is a kind of Quantity. Java records can't extend one another, and money allows only some of
 * Quantity's operations (Table 11.5), so it is its own record with the same operation names. Multiplying money by a
 * quantity and dividing money by money aren't meaningful and don't exist; dividing money by a non-monetary quantity
 * gives a {@link CostPerUnit}. Operations never change their operands; division keeps 34 significant digits.
 * Two amounts are {@code equals} when their values (not their scales) and currencies are equal.
 *
 * @param amount the number of major units, e.g. 2.50 for £2.50
 * @param currency the currency (the book's {@code getCurrency()})
 */
public record Money(BigDecimal amount, Currency currency) {

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
    }

    /** @throws IllegalArgumentException (§11.7.1) if the currencies differ */
    public Money add(Money other) {
        requireSameCurrency(other, "§11.7.1");
        return new Money(amount.add(other.amount), currency);
    }

    /** @throws IllegalArgumentException (§11.7.1) if the currencies differ */
    public Money subtract(Money other) {
        requireSameCurrency(other, "§11.7.1");
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money multiply(BigDecimal multiplier) {
        return new Money(amount.multiply(Objects.requireNonNull(multiplier, "multiplier")), currency);
    }

    /** @throws ArithmeticException if {@code divisor} is zero */
    public Money divide(BigDecimal divisor) {
        return new Money(amount.divide(Objects.requireNonNull(divisor, "divisor"), MathContext.DECIMAL128), currency);
    }

    /**
     * The cost of one of {@code quantity}'s units, e.g. £10 for 4 kg is £2.50 per kg (Table 11.5).
     *
     * @throws ArithmeticException if {@code quantity}'s amount is zero
     */
    public CostPerUnit divide(Quantity quantity) {
        Objects.requireNonNull(quantity, "quantity");
        return new CostPerUnit(divide(quantity.amount()), quantity.metric());
    }

    /** Rounds as for any quantity (§11.7.3). */
    public Money round(RoundingPolicy policy) {
        return new Money(policy.apply(amount), currency);
    }

    /** @throws IllegalArgumentException (§11.7.2) if the currencies differ */
    public boolean equalTo(Money other) {
        return compare(other) == 0;
    }

    /** @throws IllegalArgumentException (§11.7.2) if the currencies differ */
    public boolean greaterThan(Money other) {
        return compare(other) > 0;
    }

    /** @throws IllegalArgumentException (§11.7.2) if the currencies differ */
    public boolean lessThan(Money other) {
        return compare(other) < 0;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money other && currency.equals(other.currency) && amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros(), currency);
    }

    private int compare(Money other) {
        requireSameCurrency(other, "§11.7.2");
        return amount.compareTo(other.amount);
    }

    private void requireSameCurrency(Money other, String section) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(section + " amounts must be in the same currency: "
                    + currency.alphabeticCode() + " and " + other.currency.alphabeticCode());
        }
    }
}
