package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * The buyer receives a refund against a purchase order (§9.20).
 *
 * @param authorization who approved it
 * @param line the line paid for; nullable, meaning the whole order
 * @param invoiceIdentifier the invoice it answers; nullable
 * @param payment the amount, dates and method
 */
public record AcceptRefundEvent(
        Authorization authorization, OrderLineIdentifier line, String invoiceIdentifier, OrderPayment payment)
        implements PaymentEvent {

    public AcceptRefundEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(invoiceIdentifier, "invoiceIdentifier");
        Objects.requireNonNull(payment, "payment");
    }
}
