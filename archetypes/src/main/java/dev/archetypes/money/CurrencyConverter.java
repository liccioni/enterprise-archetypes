package dev.archetypes.money;

import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Keeps current and past exchange rates and converts money with them, like a bureau de change (§11.8.2).
 *
 * <p>Exchange rate types (§11.8.1) aren't modelled yet, so a currency pair has at most one rate at any instant.
 */
public interface CurrencyConverter {

    /**
     * Records a rate.
     *
     * @throws IllegalArgumentException if its validity overlaps another rate for the same pair of currencies
     */
    void addExchangeRate(ExchangeRate rate);

    /** The rates from {@code from} to {@code to} whose validity overlaps {@code window}, earliest first. */
    List<ExchangeRate> exchangeRates(Currency from, Currency to, ValidityPeriod window);

    /** The rate from {@code from} to {@code to} valid at {@code at}, if any. */
    Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, Instant at);

    /**
     * {@code amount} in {@code to} at {@code rate}, unrounded.
     *
     * @throws IllegalArgumentException (§11.8.2) unless the rate goes from {@code amount}'s currency to {@code to}
     */
    default Money exchange(Money amount, Currency to, ExchangeRate rate) {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(rate, "rate");
        if (!rate.fromCurrency().equals(amount.currency()) || !rate.toCurrency().equals(to)) {
            throw new IllegalArgumentException("§11.8.2 the rate converts " + rate.fromCurrency().alphabeticCode()
                    + " to " + rate.toCurrency().alphabeticCode() + ", not " + amount.currency().alphabeticCode()
                    + " to " + to.alphabeticCode());
        }
        return new Money(amount.amount().multiply(rate.rate()), to);
    }
}
