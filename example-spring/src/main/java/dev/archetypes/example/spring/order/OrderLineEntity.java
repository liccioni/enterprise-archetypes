package dev.archetypes.example.spring.order;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The persistence shape of an {@link dev.archetypes.order.OrderLine}: a child row of its order (Decision 5), so the
 * line receivers can be queried in SQL. Line identifiers are unique only within an order, so the row has a surrogate
 * key of its own.
 */
@Entity
@Table(name = "order_line")
public class OrderLineEntity {

    @Id
    @GeneratedValue
    Long pk;

    @Column(nullable = false, length = 100)
    String lineIdentifier;

    @Column(nullable = false, length = 100)
    String productType;

    @Column(length = 100)
    String serialNumber;

    @Column(nullable = false, length = 2000)
    String description;

    @Column(name = "line_comment", length = 2000)
    String comment;

    int numberOrdered;

    @Column(nullable = false, precision = Columns.AMOUNT_PRECISION, scale = Columns.AMOUNT_SCALE)
    BigDecimal unitPrice;

    @Column(nullable = false, length = 3)
    String currencyCode;

    @Column(columnDefinition = Columns.INSTANT)
    Instant expectedDeliveryDate;

    @Embedded
    DeliveryReceiverEmbeddable receiver;

    /** The line's taxes as a JSON array. */
    @Column(nullable = false, length = 4000)
    String taxes;

    @ElementCollection
    @CollectionTable(name = "order_line_charge", joinColumns = @JoinColumn(name = "order_line_pk"))
    @OrderColumn(name = "list_index")
    List<ChargeLineEmbeddable> charges = new ArrayList<>();

    protected OrderLineEntity() {}

    OrderLineEntity(String lineIdentifier, String productType, String serialNumber, String description,
            String comment, int numberOrdered, BigDecimal unitPrice, String currencyCode,
            Instant expectedDeliveryDate, DeliveryReceiverEmbeddable receiver, String taxes) {
        this.lineIdentifier = lineIdentifier;
        this.productType = productType;
        this.serialNumber = serialNumber;
        this.description = description;
        this.comment = comment;
        this.numberOrdered = numberOrdered;
        this.unitPrice = unitPrice;
        this.currencyCode = currencyCode;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.receiver = receiver;
        this.taxes = taxes;
    }
}
