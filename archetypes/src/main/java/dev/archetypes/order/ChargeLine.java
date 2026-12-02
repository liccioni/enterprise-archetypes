package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import java.util.List;
import java.util.Objects;

/**
 * An extra charge, such as delivery or packaging, on an order or on one of its lines (§9.8).
 *
 * @param id unique within the order, across lines and charges
 * @param amount the charge before tax
 * @param description what the charge is for
 * @param comment nullable
 * @param taxes at least one, even if zero-rated (§9.9)
 */
public record ChargeLine(
        OrderLineIdentifier id, Money amount, String description, String comment, List<TaxOnLine> taxes) {

    public ChargeLine {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(amount, "amount");
        Preconditions.requireNonBlank(description, "description");
        Preconditions.requireNullOrNonBlank(comment, "comment");
        taxes = List.copyOf(Objects.requireNonNull(taxes, "taxes"));
        if (taxes.isEmpty()) {
            throw new IllegalArgumentException("§9.9 a charge line carries at least one tax, even a zero one");
        }
    }

    /** The sum of the taxes on {@link #amount()}. */
    public Money taxTotal() {
        return OrderLine.taxOn(amount, taxes);
    }

    /** The amount plus its taxes. */
    public Money total() {
        return amount.add(taxTotal());
    }
}
