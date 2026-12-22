package dev.archetypes.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Keeps current and past exchange rates and converts money with them, like a bureau de change (§11.8.2).
 *
 * <p>It also keeps exchange rate types (§11.8.1). A rate may name one, and rates for one currency pair may overlap
 * only if their types differ, so a pair has at most one rate of each type, and one untyped rate, at any instant.
 * The queries without a type see only untyped rates, so callers that never use types see one rate per instant.
 */
public interface CurrencyConverter {

    /**
     * Records a rate.
     *
     * @throws IllegalArgumentException if its validity overlaps another rate for the same pair of currencies and the
     *     same type, or (§11.8.2) if it names a type this converter doesn't keep
     */
    void addExchangeRate(ExchangeRate rate);

    /** The untyped rates from {@code from} to {@code to} whose validity overlaps {@code window}, earliest first. */
    default List<ExchangeRate> exchangeRates(Currency from, Currency to, ValidityPeriod window) {
        return exchangeRates(from, to, null, window);
    }

    /**
     * The rates of type {@code rateType} from {@code from} to {@code to} whose validity overlaps {@code window},
     * earliest first; empty if no type has that identifier.
     *
     * @param rateType a type's identifier; null for untyped rates
     */
    List<ExchangeRate> exchangeRates(Currency from, Currency to, String rateType, ValidityPeriod window);

    /** The untyped rate from {@code from} to {@code to} valid at {@code at}, if any. */
    default Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, Instant at) {
        return exchangeRateAt(from, to, null, at);
    }

    /**
     * The rate of type {@code rateType} from {@code from} to {@code to} valid at {@code at}, if any; empty if no type
     * has that identifier.
     *
     * @param rateType a type's identifier; null for the untyped rate
     */
    Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, String rateType, Instant at);

    /**
     * Every rate from {@code from} to {@code to} that may be offered at {@code at} in {@code context} (§11.8.1): the
     * rate is valid, and its type is valid and applicable. Typed rates come first, in the order their types were
     * added, then the untyped rate, which applies to everyone. Choosing among them is the caller's call.
     *
     * @throws java.util.NoSuchElementException if a rule of a type valid at {@code at} names a fact the context
     *     lacks, whether or not that type has a rate for the pair
     */
    List<ExchangeRate> applicableExchangeRates(Currency from, Currency to, Instant at, RuleContext context);

    /**
     * Keeps a type for rates to name (§11.8.2).
     *
     * @throws IllegalArgumentException if a type with that identifier is already kept
     */
    void addExchangeRateType(ExchangeRateType type);

    /** The types in the order they were added. */
    List<ExchangeRateType> exchangeRateTypes();

    /**
     * The kept type with that identifier, if any.
     *
     * @throws NullPointerException if {@code identifier} is null
     */
    Optional<ExchangeRateType> findExchangeRateType(String identifier);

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
