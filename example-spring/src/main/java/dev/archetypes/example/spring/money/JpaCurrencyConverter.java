package dev.archetypes.example.spring.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.ExchangeRateType;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The library's currency converter (§11.8) over the database (Phase 18a), with the rules of the library's in-memory
 * one: a rate names only a type kept here, rates for a pair overlap only if their types differ, and the queries
 * without a type see only untyped rates. Types are stored without applicability rules, so one with rules is refused
 * and every stored type applies whenever it is valid.
 */
@Component
@Transactional
public class JpaCurrencyConverter implements CurrencyConverter {

    private static final Comparator<ExchangeRate> EARLIEST_FIRST = Comparator.comparing(
            rate -> rate.validity().validFrom(), Comparator.nullsFirst(Comparator.naturalOrder()));

    private final ExchangeRateRepository rates;
    private final ExchangeRateTypeRepository types;
    private final CurrencyRegistry currencies;

    JpaCurrencyConverter(ExchangeRateRepository rates, ExchangeRateTypeRepository types, CurrencyRegistry currencies) {
        this.rates = rates;
        this.types = types;
        this.currencies = currencies;
    }

    @Override
    public void addExchangeRate(ExchangeRate rate) {
        Objects.requireNonNull(rate, "rate");
        if (rate.rateType() != null && !types.existsById(rate.rateType())) {
            throw new IllegalArgumentException("§11.8.2 no exchange rate type " + rate.rateType() + " is kept");
        }
        if (ofType(rate.fromCurrency(), rate.toCurrency(), rate.rateType())
                .anyMatch(r -> r.validity().overlaps(rate.validity()))) {
            throw new IllegalArgumentException("a rate from " + rate.fromCurrency().alphabeticCode() + " to "
                    + rate.toCurrency().alphabeticCode() + (rate.rateType() == null ? "" : " of type " + rate.rateType())
                    + " already applies during " + rate.validity());
        }
        rates.save(new ExchangeRateEntity(rate));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeRate> exchangeRates(Currency from, Currency to, String rateType, ValidityPeriod window) {
        Objects.requireNonNull(window, "window");
        return ofType(from, to, rateType).filter(r -> r.validity().overlaps(window)).sorted(EARLIEST_FIRST).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExchangeRate> exchangeRateAt(Currency from, Currency to, String rateType, Instant at) {
        Objects.requireNonNull(at, "at");
        return ofType(from, to, rateType).filter(r -> r.validity().contains(at)).findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeRate> applicableExchangeRates(Currency from, Currency to, Instant at, RuleContext context) {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(context, "context");
        List<ExchangeRate> applicable = new ArrayList<>();
        for (ExchangeRateType type : exchangeRateTypes()) {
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
        if (!type.applicabilityRules().isEmpty()) {
            throw new IllegalArgumentException("this app stores exchange rate types without applicability rules");
        }
        if (types.existsById(type.identifier())) {
            throw new IllegalArgumentException("§11.8.2 an exchange rate type " + type.identifier() + " is already kept");
        }
        types.save(new ExchangeRateTypeEntity(type));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeRateType> exchangeRateTypes() {
        return types.findAll().stream().map(ExchangeRateTypeEntity::toType)
                .sorted(Comparator.comparing(ExchangeRateType::identifier)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExchangeRateType> findExchangeRateType(String identifier) {
        return types.findById(Objects.requireNonNull(identifier, "identifier")).map(ExchangeRateTypeEntity::toType);
    }

    private Stream<ExchangeRate> ofType(Currency from, Currency to, String rateType) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return rates.findByFromCurrencyAndToCurrency(from.alphabeticCode(), to.alphabeticCode()).stream()
                .filter(entity -> Objects.equals(entity.rateType, rateType))
                .map(entity -> entity.toRate(currencies));
    }
}
