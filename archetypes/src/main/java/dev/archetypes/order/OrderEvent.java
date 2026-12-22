package dev.archetypes.order;

/**
 * Something that happens to an order once it is assembled (§9.11). An order accepts events with
 * {@link Order#accept(OrderEvent)} and keeps them as its audit trail.
 *
 * <p>The book's {@code orderIdentifier} is implied by the order holding the event, and its {@code processed} flag by
 * processing being synchronous, so neither is a component.
 */
public sealed interface OrderEvent
        permits OpenEvent,
                CloseEvent,
                CancelEvent,
                AmendOrderLineEvent,
                AmendPartySummaryEvent,
                AmendTermsAndConditionsEvent,
                DespatchEvent,
                ReceiptEvent,
                PaymentEvent,
                DiscountEvent {

    /** Who authorized the event; {@link Authorization#NONE} if no one needed to. */
    Authorization authorization();
}
