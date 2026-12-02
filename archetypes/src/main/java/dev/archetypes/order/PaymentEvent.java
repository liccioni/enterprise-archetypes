package dev.archetypes.order;

/**
 * Money asked for, paid or refunded against an order, or one of its lines (§9.20).
 *
 * <p>A sales order accepts payments and makes refunds; a purchase order makes payments and accepts refunds; both
 * take invoices. Refunds are also accepted once the order is cancelled.
 */
public sealed interface PaymentEvent extends OrderEvent
        permits InvoiceEvent, MakePaymentEvent, AcceptRefundEvent, AcceptPaymentEvent, MakeRefundEvent {

    /** The order line paid for (not a charge line); null when the payment is for the whole order. */
    OrderLineIdentifier line();

    /** The invoice the payment answers; nullable, as a payment may come before its invoice (§9.21). */
    String invoiceIdentifier();

    /** The amount, in the order's currency and positive. */
    OrderPayment payment();
}
