package dev.archetypes.order;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Shared values for the order tests. */
final class Fixtures {

    static final Currency GBP = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));
    static final Currency EUR = Currency.iso("EUR", "€", "c", List.of(IsoCountryCode.of("FR")));
    static final Currency USD = Currency.iso("USD", "$", "¢", List.of(IsoCountryCode.of("US")));

    static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    static final Instant T2 = Instant.parse("2026-12-02T09:00:00Z");
    static final Instant T3 = Instant.parse("2026-12-03T09:00:00Z");

    static final ProductIdentifier WIDGET = new ProductIdentifier("widget");

    static final TaxOnLine VAT = new TaxOnLine("VAT", new BigDecimal("17.5"), null);
    static final TaxOnLine ZERO_VAT = new TaxOnLine("VAT", BigDecimal.ZERO, "zero rated");

    static final PartySummary ACME = summary("acme", "Acme Widgets Ltd");
    static final PartySummary BOB = summary("bob", "Bob Jones");
    static final PartySummary CAROL = summary("carol", "Carol Smith");
    /** A sales agent: on the selling side, so never also a buyer in one order (§9.6). */
    static final PartySummary EVE = summary("eve", "Eve Agent");
    static final DeliveryReceiver BOB_RECEIVER = new DeliveryReceiver(BOB, "leave with neighbour");
    static final DeliveryReceiver CAROL_RECEIVER = new DeliveryReceiver(CAROL, null);

    private Fixtures() {}

    static PartySummary summary(String id, String name) {
        return new PartySummary(new PartyIdentifier(id), null, name, "1 High Street, London", null, null);
    }

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    static Money eur(String amount) {
        return new Money(new BigDecimal(amount), EUR);
    }

    static Money usd(String amount) {
        return new Money(new BigDecimal(amount), USD);
    }

    static OrderLineIdentifier id(int sequence) {
        return OrderLineIdentifier.of(sequence);
    }

    /** A line of {@code number} widgets at {@code unitPrice} with VAT, no receiver and no charges. */
    static OrderLine line(int sequence, int number, Money unitPrice) {
        return new OrderLine(id(sequence), WIDGET, null, "Widget", null, number, unitPrice, null, null,
                List.of(VAT), List.of());
    }

    static OrderLine line(int sequence, int number, String pounds) {
        return line(sequence, number, gbp(pounds));
    }

    /** An INITIALIZING order of {@code kind} with the four mandatory roles, an order receiver and {@code lines}. */
    static Order ready(OrderKind kind, OrderLine... lines) {
        Order order = kind == OrderKind.SALES
                ? Order.salesOrder(new OrderIdentifier("order-1"), T1, "web")
                : Order.purchaseOrder(new OrderIdentifier("order-1"), T1, "web");
        order = order.withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, BOB)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withOrderReceiver(BOB_RECEIVER);
        for (OrderLine line : lines) {
            order = order.withLine(line);
        }
        return order;
    }

    static Order open(OrderKind kind, OrderLine... lines) {
        return ready(kind, lines).accept(new OpenEvent(Authorization.NONE));
    }
}
