package dev.archetypes.order;

import dev.archetypes.money.Payment;
import java.util.Objects;

/**
 * A payment made or asked for against an order (§9.20).
 *
 * <p>The book's optional snapshots of the payer's and payee's accounts are left for later.
 *
 * @param payment the amount, dates and method
 */
public record OrderPayment(Payment payment) {

    public OrderPayment {
        Objects.requireNonNull(payment, "payment");
    }
}
