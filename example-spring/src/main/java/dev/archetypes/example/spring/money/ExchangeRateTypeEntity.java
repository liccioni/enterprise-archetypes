package dev.archetypes.example.spring.money;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.ExchangeRateType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;

/** An exchange rate type (§11.8.1) as stored: without applicability rules, which this app doesn't keep. */
@Entity
@Table(name = "exchange_rate_type")
class ExchangeRateTypeEntity {

    @Id
    @Column(length = 64)
    String identifier;

    String description;

    @Column(name = "valid_from")
    Instant validFrom;

    @Column(name = "valid_to")
    Instant validTo;

    protected ExchangeRateTypeEntity() {}

    ExchangeRateTypeEntity(ExchangeRateType type) {
        this.identifier = type.identifier();
        this.description = type.description();
        this.validFrom = type.validity().validFrom();
        this.validTo = type.validity().validTo();
    }

    ExchangeRateType toType() {
        return new ExchangeRateType(identifier, description, new ValidityPeriod(validFrom, validTo), List.of());
    }
}
