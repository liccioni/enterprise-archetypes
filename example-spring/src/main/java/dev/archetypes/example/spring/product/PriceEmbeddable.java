package dev.archetypes.example.spring.product;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Lob;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * The persistence shape of a {@link dev.archetypes.product.Price}: the amount and its currency's code (Decision 2),
 * the validity, and the preconditions' {@link dev.archetypes.rule.RuleSet} as JSON (Decision 3), or {@code null}.
 */
@Embeddable
public class PriceEmbeddable {

    @Column(nullable = false, precision = Columns.AMOUNT_PRECISION, scale = Columns.AMOUNT_SCALE)
    BigDecimal amount;

    @Column(nullable = false, length = 3)
    String currencyCode;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validFrom;

    @Column(columnDefinition = Columns.INSTANT)
    Instant validTo;

    @Lob
    String preconditions;

    protected PriceEmbeddable() {}

    PriceEmbeddable(BigDecimal amount, String currencyCode, Instant validFrom, Instant validTo, String preconditions) {
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.preconditions = preconditions;
    }
}
