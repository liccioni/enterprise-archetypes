package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * The seller asks for payment (§9.20). An invoice isn't a payment: it counts towards
 * {@link Order#amountInvoiced()}, not {@link Order#amountPaid()}.
 *
 * @param authorization who approved it
 * @param line the line invoiced; nullable, meaning the whole order
 * @param invoiceIdentifier the invoice's own identifier
 * @param payment the amount asked for, with its due date
 * @param despatchIdentifier the despatch the invoice covers; nullable, and not checked against the trail
 */
public record InvoiceEvent(
        Authorization authorization,
        OrderLineIdentifier line,
        String invoiceIdentifier,
        OrderPayment payment,
        String despatchIdentifier)
        implements PaymentEvent {

    public InvoiceEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNonBlank(invoiceIdentifier, "invoiceIdentifier");
        Objects.requireNonNull(payment, "payment");
        Preconditions.requireNullOrNonBlank(despatchIdentifier, "despatchIdentifier");
    }
}
