package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Money;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Some number of one product on an order (§9.5).
 *
 * <p>Identical items share a line; an item tracked by serial number gets a line of its own. The book's
 * {@code productType} is a reference to the product type; here it is the type's identifier, as Product keeps types
 * in its catalog.
 *
 * @param id unique within the order, across lines and charges
 * @param productType the product type ordered
 * @param serialNumber the instance ordered, if tracked; nullable, and then {@code numberOrdered} is 1
 * @param description what is ordered
 * @param comment nullable
 * @param numberOrdered at least 1
 * @param unitPrice the price of one item
 * @param expectedDeliveryDate nullable
 * @param receiver who receives this line, if not the order's receiver; nullable
 * @param taxes on the line's value; at least one, even if zero-rated (§9.9)
 * @param charges the line's own charges, with identifiers distinct from the line's and each other's
 */
public record OrderLine(
        OrderLineIdentifier id,
        ProductIdentifier productType,
        SerialNumber serialNumber,
        String description,
        String comment,
        int numberOrdered,
        Money unitPrice,
        Instant expectedDeliveryDate,
        DeliveryReceiver receiver,
        List<TaxOnLine> taxes,
        List<ChargeLine> charges) {

    public OrderLine {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(productType, "productType");
        Preconditions.requireNonBlank(description, "description");
        Preconditions.requireNullOrNonBlank(comment, "comment");
        Objects.requireNonNull(unitPrice, "unitPrice");
        taxes = List.copyOf(Objects.requireNonNull(taxes, "taxes"));
        charges = List.copyOf(Objects.requireNonNull(charges, "charges"));
        if (numberOrdered < 1) {
            throw new IllegalArgumentException("§9.5 numberOrdered must be at least 1: " + numberOrdered);
        }
        if (serialNumber != null && numberOrdered != 1) {
            throw new IllegalArgumentException("§9.5 a line for a numbered instance orders exactly 1");
        }
        if (taxes.isEmpty()) {
            throw new IllegalArgumentException("§9.9 an order line carries at least one tax, even a zero one");
        }
        Set<OrderLineIdentifier> ids = new HashSet<>();
        ids.add(id);
        for (ChargeLine charge : charges) {
            if (!ids.add(charge.id())) {
                throw new IllegalArgumentException("§9.8 line identifier already used: " + charge.id().identifier());
            }
            if (!charge.amount().currency().equals(unitPrice.currency())) {
                throw new IllegalArgumentException("§9.3 an order's amounts must be in one currency: "
                        + unitPrice.currency().alphabeticCode() + " and "
                        + charge.amount().currency().alphabeticCode());
            }
        }
    }

    /** The unit price times the number ordered. */
    public Money value() {
        return unitPrice.multiply(BigDecimal.valueOf(numberOrdered));
    }

    /** The value plus its taxes, plus the line's charges and their taxes; unrounded. */
    public Money total() {
        Money total = value().add(taxOn(value(), taxes));
        for (ChargeLine charge : charges) {
            total = total.add(charge.total());
        }
        return total;
    }

    /** A copy of this line for {@code numberOrdered} items. */
    public OrderLine withNumberOrdered(int numberOrdered) {
        return new OrderLine(id, productType, serialNumber, description, comment, numberOrdered, unitPrice,
                expectedDeliveryDate, receiver, taxes, charges);
    }

    static Money taxOn(Money amount, List<TaxOnLine> taxes) {
        Money total = amount.multiply(BigDecimal.ZERO);
        for (TaxOnLine tax : taxes) {
            total = total.add(tax.calculateTax(amount));
        }
        return total;
    }
}
