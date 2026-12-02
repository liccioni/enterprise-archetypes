package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * The seller refunds money against a sales order (§9.20).
 *
 * @param authorization who approved it
 * @param line the line paid for; nullable, meaning the whole order
 * @param invoiceIdentifier the invoice it answers; nullable
 * @param payment the amount, dates and method
 */
public record MakeRefundEvent(
        Authorization authorization, OrderLineIdentifier line, String invoiceIdentifier, OrderPayment payment)
        implements PaymentEvent {

    public MakeRefundEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(invoiceIdentifier, "invoiceIdentifier");
        Objects.requireNonNull(payment, "payment");
    }
}
