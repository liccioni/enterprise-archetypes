package dev.archetypes.example.spring.quantity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** A standard conversion (§10.6) as stored: its units by reference and its factor. */
@Entity
@Table(name = "unit_conversion")
class UnitConversionEntity {

    @Id
    UUID id;

    @Column(length = 128)
    String source;

    @Column(length = 128)
    String target;

    @Column(precision = 19, scale = 9)
    BigDecimal factor;

    protected UnitConversionEntity() {}

    UnitConversionEntity(String source, String target, BigDecimal factor) {
        this.id = UUID.randomUUID();
        this.source = source;
        this.target = target;
        this.factor = factor;
    }
}
