package dev.archetypes.example.spring.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.ExchangeRateType;
import dev.archetypes.rule.RuleContext;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The library's currency converter (§11.8) over the database (Phase 18a), with the rules of the library's in-memory
 * one: a rate names only a type kept here, rates for a pair overlap only if their types differ, and the queries
 * without a type see only untyped rates. Types are stored without applicability rules, so one with rules is refused
 * and every stored type applies whenever it is valid.
 *
 * <p>Adding a rate first locks the one row of {@code exchange_rate_lock}, so two requests can't both pass the overlap
 * check before either stores its rate.
 */
@Component
@Transactional
public class JpaCurrencyConverter implements CurrencyConverter {

    /** A stored rate and the id it is kept under, by which it can be ended. */
    public record StoredExchangeRate(UUID id, ExchangeRate rate) {}

    private static final Comparator<ExchangeRate> EARLIEST_FIRST = Comparator.comparing(
            rate -> rate.validity().validFrom(), Comparator.nullsFirst(Comparator.naturalOrder()));

    private final ExchangeRateRepository rates;
    private final ExchangeRateTypeRepository types;
    private final CurrencyRegistry currencies;
    private final EntityManager entityManager;

    JpaCurrencyConverter(ExchangeRateRepository rates, ExchangeRateTypeRepository types, CurrencyRegistry currencies,
            EntityManager entityManager) {
        this.rates = rates;
        this.types = types;
        this.currencies = currencies;
        this.entityManager = entityManager;
    }

    @Override
    public void addExchangeRate(ExchangeRate rate) {
        store(rate);
    }

    /**
     * Adds {@code rate} as {@link #addExchangeRate} does.
     *
     * @return the id the rate is kept under
     */
    public UUID store(ExchangeRate rate) {
        Objects.requireNonNull(rate, "rate");
        if (rate.rate().stripTrailingZeros().scale() > 9 || rate.rate().precision() - rate.rate().scale() > 10) {
            throw new IllegalArgumentException("a rate is kept to at most 10 digits before the point and 9 after: "
                    + rate.rate().toPlainString());
        }
        if (rate.rateType() != null && !types.existsById(rate.rateType())) {
            throw new IllegalArgumentException("§11.8.2 no exchange rate type " + rate.rateType() + " is kept");
        }
        // held until this transaction ends, so the next writer's check sees this rate
        entityManager.createNativeQuery("select id from exchange_rate_lock where id = 1 for update").getSingleResult();
        if (existing(rate) != null) {
            throw new IllegalArgumentException("a rate from " + rate.fromCurrency().alphabeticCode() + " to "
                    + rate.toCurrency().alphabeticCode() + (rate.rateType() == null ? "" : " of type " + rate.rateType())
                    + " already applies " + during(existing(rate)));
        }
        return rates.save(new ExchangeRateEntity(rate)).id;
    }

    /** The stored rates of a pair and type (null for untyped), each with its id, in no particular order. */
    @Transactional(readOnly = true)
    public List<StoredExchangeRate> storedExchangeRates(Currency from, Currency to, String rateType) {
        return entitiesOfType(from, to, rateType).map(entity -> new StoredExchangeRate(entity.id,
                entity.toRate(currencies))).toList();
    }

    /**
     * Ends the rate kept under {@code id} at {@code end}. A rate can only be ended earlier than it ends now, never
     * extended, so ending one can't make it overlap another.
     *
     * @return the ended rate, or empty if no rate is kept under {@code id}
     * @throws IllegalArgumentException if {@code end} is later than the rate's end, or not after its start
     */
    public Optional<StoredExchangeRate> endExchangeRate(UUID id, Instant end) {
        Objects.requireNonNull(end, "validTo");
        return rates.findById(Objects.requireNonNull(id, "id")).map(entity -> {
            if (entity.validTo != null && end.isAfter(entity.validTo)) {
                throw new IllegalArgumentException("a rate can only be ended earlier: this one ends on "
                        + date(entity.validTo));
            }
            if (entity.validFrom != null && !end.isAfter(entity.validFrom)) {
                throw new IllegalArgumentException("a rate can't end before it starts: this one starts on "
                        + date(entity.validFrom));
            }
            entity.validTo = end;
            return new StoredExchangeRate(entity.id, entity.toRate(currencies));
        });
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

    /** The stored rate of the same pair and type whose validity overlaps {@code rate}'s, or null. */
    private ValidityPeriod existing(ExchangeRate rate) {
        return ofType(rate.fromCurrency(), rate.toCurrency(), rate.rateType())
                .map(ExchangeRate::validity).filter(validity -> validity.overlaps(rate.validity()))
                .findFirst().orElse(null);
    }

    /** A validity in plain dates, e.g. "from 2026-01-01 to 2026-03-01" or "from 2026-01-01 until further notice". */
    private static String during(ValidityPeriod validity) {
        String from = validity.validFrom() == null ? "from the start" : "from " + date(validity.validFrom());
        return from + (validity.validTo() == null ? " until further notice" : " to " + date(validity.validTo()));
    }

    private static String date(Instant instant) {
        return instant.atOffset(java.time.ZoneOffset.UTC).toLocalDate().toString();
    }

    private Stream<ExchangeRate> ofType(Currency from, Currency to, String rateType) {
        return entitiesOfType(from, to, rateType).map(entity -> entity.toRate(currencies));
    }

    private Stream<ExchangeRateEntity> entitiesOfType(Currency from, Currency to, String rateType) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return rates.findByFromCurrencyAndToCurrency(from.alphabeticCode(), to.alphabeticCode()).stream()
                .filter(entity -> Objects.equals(entity.rateType, rateType));
    }
}
