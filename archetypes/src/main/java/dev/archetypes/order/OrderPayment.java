package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Payment;
import java.util.Objects;

/**
 * A payment made or asked for against an order (§9.20).
 *
 * <p>The two accounts are snapshots (§9.20, Figure 9.20): text naming each account as it was when the payment
 * happened, not a link to an account record, since the book has no Account archetype (§11.9.2). The order never
 * reads them; they don't change any amount or balance.
 *
 * @param payment the amount, dates and method
 * @param toAccount the account the money goes into; nullable, meaning no snapshot
 * @param fromAccount the account the money comes from; nullable, meaning no snapshot
 */
public record OrderPayment(Payment payment, String toAccount, String fromAccount) {

    public OrderPayment {
        Objects.requireNonNull(payment, "payment");
        Preconditions.requireNullOrNonBlank(toAccount, "toAccount");
        Preconditions.requireNullOrNonBlank(fromAccount, "fromAccount");
    }

    /** A payment with no account snapshots. */
    public OrderPayment(Payment payment) {
        this(payment, null, null);
    }
}
