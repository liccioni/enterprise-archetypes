package dev.archetypes.money;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * The price of one currency in another over a period (§11.8.1): one unit of {@code fromCurrency} buys {@code rate}
 * units of {@code toCurrency}.
 *
 * @param fromCurrency the currency sold
 * @param toCurrency the currency bought; different from {@code fromCurrency}
 * @param rate positive
 * @param validity when the rate applies (the book's {@code validFrom}/{@code validTo})
 * @param rateType the identifier of the rate's {@link ExchangeRateType}; nullable (an untyped rate), but not blank
 */
public record ExchangeRate(
        Currency fromCurrency, Currency toCurrency, BigDecimal rate, ValidityPeriod validity, String rateType) {

    public ExchangeRate {
        Objects.requireNonNull(fromCurrency, "fromCurrency");
        Objects.requireNonNull(toCurrency, "toCurrency");
        Objects.requireNonNull(rate, "rate");
        Objects.requireNonNull(validity, "validity");
        Preconditions.requireNullOrNonBlank(rateType, "rateType");
        if (fromCurrency.equals(toCurrency)) {
            throw new IllegalArgumentException("an exchange rate needs two different currencies");
        }
        if (rate.signum() <= 0) {
            throw new IllegalArgumentException("rate must be positive");
        }
    }

    /** An untyped rate. */
    public ExchangeRate(Currency fromCurrency, Currency toCurrency, BigDecimal rate, ValidityPeriod validity) {
        this(fromCurrency, toCurrency, rate, validity, null);
    }
}
