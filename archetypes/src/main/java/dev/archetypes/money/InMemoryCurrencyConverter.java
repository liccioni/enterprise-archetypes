package dev.archetypes.money;

import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** A {@link CurrencyConverter} that keeps its rates in memory. Not thread-safe. */
public final class InMemoryCurrencyConverter implements CurrencyConverter {

    private static final Comparator<ExchangeRate> EARLIEST_FIRST = Comparator.comparing(
            rate -> rate.validity().validFrom(), Comparator.nullsFirst(Comparator.naturalOrder()));

    private final List<ExchangeRate> rates = new ArrayList<>();

    @Override
    public void addExchangeRate(ExchangeRate rate) {
        Objects.requireNonNull(rate, "rate");
        if (pair(rate.fromCurrency(), rate.toCurrency()).anyMatch(r -> r.validity().overlaps(rate.validity()))) {
            throw new IllegalArgumentException("a rate from " + rate.fromCurrency().alphabeticCode() + " to "
                    + rate.toCurrency().alphabeticCode() + " already applies during " + rate.validity());
        }
        rates.add(rate);
    }

    @Override
    public List<ExchangeRate> exchangeRates(Currency from, Currency to, ValidityPeriod window) {
        Objects.requireNonNull(window, "window");
        return pair(from, to).filter(r -> r.validity().overlaps(window)).sorted(EARLIEST_FIRST).toList();
    }

    @Override
    public Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, Instant at) {
        Objects.requireNonNull(at, "at");
        return pair(from, to).filter(r -> r.validity().contains(at)).findFirst();
    }

    private Stream<ExchangeRate> pair(Currency from, Currency to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return rates.stream().filter(r -> r.fromCurrency().equals(from) && r.toCurrency().equals(to));
    }
}
