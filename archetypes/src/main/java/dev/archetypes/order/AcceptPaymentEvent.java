package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * The seller receives payment against a sales order (§9.20).
 *
 * @param authorization who approved it
 * @param line the line paid for; nullable, meaning the whole order
 * @param invoiceIdentifier the invoice it answers; nullable
 * @param payment the amount, dates and method
 */
public record AcceptPaymentEvent(
        Authorization authorization, OrderLineIdentifier line, String invoiceIdentifier, OrderPayment payment)
        implements PaymentEvent {

    public AcceptPaymentEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(invoiceIdentifier, "invoiceIdentifier");
        Objects.requireNonNull(payment, "payment");
    }
}
