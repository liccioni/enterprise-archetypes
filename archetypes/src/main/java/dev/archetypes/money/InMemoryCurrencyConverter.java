package dev.archetypes.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** A {@link CurrencyConverter} that keeps its rates and rate types in memory. Not thread-safe. */
public final class InMemoryCurrencyConverter implements CurrencyConverter {

    private static final Comparator<ExchangeRate> EARLIEST_FIRST = Comparator.comparing(
            rate -> rate.validity().validFrom(), Comparator.nullsFirst(Comparator.naturalOrder()));

    private final List<ExchangeRate> rates = new ArrayList<>();
    private final Map<String, ExchangeRateType> types = new LinkedHashMap<>();

    @Override
    public void addExchangeRate(ExchangeRate rate) {
        Objects.requireNonNull(rate, "rate");
        if (rate.rateType() != null && !types.containsKey(rate.rateType())) {
            throw new IllegalArgumentException("§11.8.2 no exchange rate type " + rate.rateType() + " is kept");
        }
        if (ofType(rate.fromCurrency(), rate.toCurrency(), rate.rateType())
                .anyMatch(r -> r.validity().overlaps(rate.validity()))) {
            throw new IllegalArgumentException("a rate from " + rate.fromCurrency().alphabeticCode() + " to "
                    + rate.toCurrency().alphabeticCode() + (rate.rateType() == null ? "" : " of type " + rate.rateType())
                    + " already applies during " + rate.validity());
        }
        rates.add(rate);
    }

    @Override
    public List<ExchangeRate> exchangeRates(Currency from, Currency to, String rateType, ValidityPeriod window) {
        Objects.requireNonNull(window, "window");
        return ofType(from, to, rateType).filter(r -> r.validity().overlaps(window)).sorted(EARLIEST_FIRST).toList();
    }

    @Override
    public Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, String rateType, Instant at) {
        Objects.requireNonNull(at, "at");
        return ofType(from, to, rateType).filter(r -> r.validity().contains(at)).findFirst();
    }

    @Override
    public List<ExchangeRate> applicableExchangeRates(Currency from, Currency to, Instant at, RuleContext context) {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(context, "context");
        List<ExchangeRate> applicable = new ArrayList<>();
        for (ExchangeRateType type : types.values()) {
            // The rules run before the lookup, so a missing fact throws whether or not the pair has a rate.
            if (type.isValidAt(at) && type.isApplicable(context)) {
                exchangeRateAt(from, to, type.identifier(), at).ifPresent(applicable::add);
            }
        }
        exchangeRateAt(from, to, at).ifPresent(applicable::add);
        return List.copyOf(applicable);
    }

    @Override
    public void addExchangeRateType(ExchangeRateType type) {
        Objects.requireNonNull(type, "type");
        if (types.putIfAbsent(type.identifier(), type) != null) {
            throw new IllegalArgumentException("§11.8.2 an exchange rate type " + type.identifier() + " is already kept");
        }
    }

    @Override
    public List<ExchangeRateType> exchangeRateTypes() {
        return List.copyOf(types.values());
    }

    @Override
    public Optional<ExchangeRateType> findExchangeRateType(String identifier) {
        return Optional.ofNullable(types.get(Objects.requireNonNull(identifier, "identifier")));
    }

    private Stream<ExchangeRate> ofType(Currency from, Currency to, String rateType) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return rates.stream().filter(r -> r.fromCurrency().equals(from) && r.toCurrency().equals(to)
                && Objects.equals(r.rateType(), rateType));
    }
}
