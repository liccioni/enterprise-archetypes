package dev.archetypes.example.spring.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.ExchangeRate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** An exchange rate (§11.8.2) as stored: its currencies by code, its validity, and its type's identifier, if any. */
@Entity
@Table(name = "exchange_rate")
class ExchangeRateEntity {

    @Id
    UUID id;

    @Column(name = "from_currency", length = 3)
    String fromCurrency;

    @Column(name = "to_currency", length = 3)
    String toCurrency;

    @Column(precision = 19, scale = 9)
    BigDecimal rate;

    @Column(name = "valid_from")
    Instant validFrom;

    @Column(name = "valid_to")
    Instant validTo;

    @Column(name = "rate_type", length = 64)
    String rateType;

    protected ExchangeRateEntity() {}

    ExchangeRateEntity(ExchangeRate rate) {
        this.id = UUID.randomUUID();
        this.fromCurrency = rate.fromCurrency().alphabeticCode();
        this.toCurrency = rate.toCurrency().alphabeticCode();
        this.rate = rate.rate();
        this.validFrom = rate.validity().validFrom();
        this.validTo = rate.validity().validTo();
        this.rateType = rate.rateType();
    }

    /** The rate, with its amount stripped of the trailing zeros the column's scale adds. */
    ExchangeRate toRate(CurrencyRegistry currencies) {
        BigDecimal stripped = rate.stripTrailingZeros();
        return new ExchangeRate(currencies.currency(fromCurrency), currencies.currency(toCurrency),
                stripped.scale() < 0 ? stripped.setScale(0) : stripped, new ValidityPeriod(validFrom, validTo),
                rateType);
    }
}
