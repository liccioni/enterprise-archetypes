package dev.archetypes.example.spring.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The highest serial number given to a product's stock, kept after the stock is delivered (Phase 16). */
@Entity
@Table(name = "serial_number_high_water")
public class SerialNumberHighWaterEntity {

    @Id
    @Column(name = "product_id", length = 100)
    String productId;

    @Column(nullable = false)
    int highest;

    protected SerialNumberHighWaterEntity() {}

    SerialNumberHighWaterEntity(String productId, int highest) {
        this.productId = productId;
        this.highest = highest;
    }
}
