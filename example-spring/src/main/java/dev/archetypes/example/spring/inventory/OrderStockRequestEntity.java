package dev.archetypes.example.spring.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A reservation request {@link OrderStock} made for a sales order, whatever became of it. */
@Entity
@Table(name = "order_stock_request")
public class OrderStockRequestEntity {

    @Id
    @Column(name = "reservation_id", length = 100)
    String reservationId;

    protected OrderStockRequestEntity() {}

    OrderStockRequestEntity(String reservationId) {
        this.reservationId = reservationId;
    }
}
