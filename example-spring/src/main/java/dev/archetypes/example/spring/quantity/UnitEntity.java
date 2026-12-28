package dev.archetypes.example.spring.quantity;

import dev.archetypes.quantity.BaseUnit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A base unit the app added (Phase 18b): in no system of units, unlike the library's SI ones. */
@Entity
@Table(name = "unit")
class UnitEntity {

    @Id
    @Column(length = 32)
    String symbol;

    @Column(length = 64)
    String name;

    String definition;

    protected UnitEntity() {}

    UnitEntity(BaseUnit unit) {
        this.symbol = unit.symbol();
        this.name = unit.name();
        this.definition = unit.definition();
    }

    BaseUnit toUnit() {
        return new BaseUnit(name, symbol, definition, null);
    }
}
