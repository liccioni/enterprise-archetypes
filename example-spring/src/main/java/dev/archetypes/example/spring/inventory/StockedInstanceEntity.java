package dev.archetypes.example.spring.inventory;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A product instance in stock, keyed by its serial number: the instance as JSON, when it arrived, and the
 * reservation holding it, if any, which is the one record of what is reserved (Phase 7v plan, Decision 5). Stock is in
 * (arrived, seq) order (Phase 7v plan, Decision 6). Never leaves {@link JpaInventory}.
 */
@Entity
@Table(name = "inventory_stock")
public class StockedInstanceEntity {

    @Id
    @Column(length = 100)
    String serialNumber;

    @Column(nullable = false, length = 100)
    String productId;

    /** The order instances were stocked in, breaking ties between equal arrival times. */
    @Column(nullable = false)
    long seq;

    @Column(nullable = false, columnDefinition = Columns.INSTANT)
    Instant arrived;

    /** The {@link dev.archetypes.product.ProductInstance}, as {@code ProductJson} writes it. */
    @Lob
    @Column(nullable = false)
    String instance;

    /**
     * For a delivery of a service, the rest of its {@link dev.archetypes.product.ServiceInstance} as
     * {@code ProductJson} writes it (service type, status and times); {@code null} for goods.
     */
    @Lob
    String serviceInstance;

    /** The identifier of the reservation holding the instance; {@code null} while it is available. */
    @Column(length = 100)
    String reservedBy;

    protected StockedInstanceEntity() {}

    StockedInstanceEntity(String serialNumber, String productId, long seq, Instant arrived, String instance) {
        this.serialNumber = serialNumber;
        this.productId = productId;
        this.seq = seq;
        this.arrived = arrived;
        this.instance = instance;
    }
}
