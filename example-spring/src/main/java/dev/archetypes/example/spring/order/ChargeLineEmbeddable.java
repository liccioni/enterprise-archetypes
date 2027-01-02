package dev.archetypes.example.spring.order;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/**
 * The persistence shape of a {@link dev.archetypes.order.ChargeLine}, on an order or on one of its lines. Its taxes
 * are a JSON array, since a value in an element collection can't hold a collection of its own.
 */
@Embeddable
public class ChargeLineEmbeddable {

    @Column(nullable = false, length = 100)
    String lineIdentifier;

    @Column(nullable = false, precision = Columns.AMOUNT_PRECISION, scale = Columns.AMOUNT_SCALE)
    BigDecimal amount;

    @Column(nullable = false, length = 3)
    String currencyCode;

    @Column(nullable = false, length = 2000)
    String description;

    @Column(name = "charge_comment", length = 2000)
    String comment;

    @Column(nullable = false, length = 4000)
    String taxes;

    protected ChargeLineEmbeddable() {}

    ChargeLineEmbeddable(String lineIdentifier, BigDecimal amount, String currencyCode, String description,
            String comment, String taxes) {
        this.lineIdentifier = lineIdentifier;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.description = description;
        this.comment = comment;
        this.taxes = taxes;
    }
}
