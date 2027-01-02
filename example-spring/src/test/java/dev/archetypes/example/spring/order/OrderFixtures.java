package dev.archetypes.example.spring.order;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Cash;
import dev.archetypes.money.Check;
import dev.archetypes.money.CreditAccount;
import dev.archetypes.money.Currency;
import dev.archetypes.money.DebitAccount;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.money.PaymentCard;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.AcceptRefundEvent;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.AmendPartySummaryEvent;
import dev.archetypes.order.AmendTermsAndConditionsEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.ChargeLine;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.DiscountEvent;
import dev.archetypes.order.InvoiceEvent;
import dev.archetypes.order.MakePaymentEvent;
import dev.archetypes.order.MakeRefundEvent;
import dev.archetypes.order.MonetaryDiscount;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.ReturnedItem;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.SerialNumber;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Orders and events for the order tests: the library's order fixtures, plus every optional field filled. */
final class OrderFixtures {

    static final CurrencyRegistry CURRENCIES = new CurrencyRegistry();
    static final Currency GBP = CURRENCIES.currency("GBP");

    static final Instant T0 = Instant.parse("2026-11-30T09:00:00.000000001Z");
    static final Instant T1 = Instant.parse("2026-12-01T09:00:00Z");
    static final Instant T2 = Instant.parse("2026-12-02T09:00:00Z");
    static final Instant T3 = Instant.parse("2026-12-03T09:00:00Z");
    static final Instant LATER = Instant.parse("2026-12-04T17:30:00.123456789Z");

    static final ProductIdentifier WIDGET = new ProductIdentifier("widget");
    static final ProductIdentifier SOFA = new ProductIdentifier("SOFA-KARLANDA");

    static final TaxOnLine VAT = new TaxOnLine("VAT", new BigDecimal("17.5"), null);
    static final TaxOnLine ZERO_VAT = new TaxOnLine("VAT", new BigDecimal("0.00"), "zero rated");

    static final PartySummary ACME = summary("acme", "Acme Widgets Ltd");
    static final PartySummary BOB = summary("bob", "Bob Jones");
    static final PartySummary CAROL = summary("carol", "Carol Smith");
    /** A summary with every optional field filled. */
    static final PartySummary ALICE = new PartySummary(new PartyIdentifier("alice"),
            new PartyRoleIdentifier("alice-sales-agent"), "Alice Smith", "1 Factory Lane, Sheffield",
            "+44 114 4960000", "alice@acme.example");
    /** A summary with every optional field empty. */
    static final PartySummary WALK_IN = new PartySummary(null, null, "Walk-in", "Shop counter", null, null);
    static final DeliveryReceiver BOB_RECEIVER = new DeliveryReceiver(BOB, "leave with neighbour");
    static final DeliveryReceiver CAROL_RECEIVER = new DeliveryReceiver(CAROL, null);

    static final PartySignature MANAGER =
            new PartySignature(new PartyIdentifier("manager"), LATER, "within my limit", null);
    static final Authorization SIGNED = new Authorization(List.of(MANAGER,
            new PartySignature(new PartyIdentifier("alice"), T2, null, null)), LATER);

    private OrderFixtures() {}

    static PartySummary summary(String id, String name) {
        return new PartySummary(new PartyIdentifier(id), null, name, "1 High Street, London", null, null);
    }

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    static OrderLineIdentifier id(int sequence) {
        return OrderLineIdentifier.of(sequence);
    }

    static OrderLine line(int sequence, int number, String pounds) {
        return new OrderLine(id(sequence), WIDGET, null, "Widget", null, number, gbp(pounds), null, null,
                List.of(VAT), List.of());
    }

    /** Twelve widgets with a comment, an expected date, a receiver of their own and a charge. */
    static OrderLine widgets() {
        return new OrderLine(id(1), WIDGET, null, "Widget", "blue ones please", 12, gbp("2.25"), T3, CAROL_RECEIVER,
                List.of(VAT), List.of(new ChargeLine(id(2), gbp("1.50"), "gift wrap", "red paper", List.of(VAT))));
    }

    /** One numbered sofa, zero rated. */
    static OrderLine sofa() {
        return new OrderLine(id(3), SOFA, new SerialNumber("SN-0001"), "Karlanda sofa", null, 1, gbp("449.50"), null,
                null, List.of(ZERO_VAT), List.of());
    }

    static PaymentCard card() {
        return new PaymentCard("Visa", "4111111111111111", "B JONES", Instant.parse("2028-12-31T23:59:59Z"),
                "2 Mill Road, Manchester", Instant.parse("2025-01-01T00:00:00Z"), "2",
                new CreditAccount(gbp("2000.00"), gbp("300")));
    }

    static Check check() {
        return new Check("Acme Widgets Ltd", "12345678", "000123", "Bob Jones", T2, "Northern Bank",
                "1 Bank Street, Leeds", "40-11-22");
    }

    /** An INITIALIZING sales order with every optional field filled, every party role, two lines and a charge. */
    static Order salesDraft() {
        return new Order(new OrderIdentifier("so-1"), OrderKind.SALES, T1.plusNanos(42), "web", "net 30", Map.of(),
                null, List.of(), List.of(), null, T0, "PO-778", List.of())
                .withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, BOB)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withParty(PartySummaryRoleInOrder.SALES_AGENT, ALICE)
                .withOrderReceiver(BOB_RECEIVER)
                .withLine(widgets())
                .withLine(sofa())
                .withChargeLine(new ChargeLine(id(4), gbp("5.00"), "delivery", "next day", List.of(VAT, ZERO_VAT)));
    }

    /**
     * A draft whose receivers stretch the optional identifiers: Alice, with a role identifier, receives the order and
     * a walk-in customer, with no identifiers at all, receives a line.
     */
    static Order receiversWithAndWithoutIdentifiers() {
        return new Order(new OrderIdentifier("so-2"), OrderKind.SALES, T1, null, null, Map.of(), null, List.of(),
                List.of(), null, null, null, List.of())
                .withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, WALK_IN)
                .withParty(PartySummaryRoleInOrder.PURCHASER, WALK_IN)
                .withOrderReceiver(new DeliveryReceiver(ALICE, "ring the bell"))
                .withLine(new OrderLine(id(1), WIDGET, null, "Widget", null, 2, gbp("2.50"), null,
                        new DeliveryReceiver(WALK_IN, null), List.of(VAT), List.of()));
    }

    /**
     * The sales draft taken through open, a line amendment, despatch with a rejection, a return added to the
     * amendment afterwards, invoice, payment, refund and close.
     */
    static Order closedSalesOrder() {
        Order order = salesDraft()
                .accept(new OpenEvent(SIGNED))
                .accept(new AmendOrderLineEvent(Authorization.NONE, "customer wants ten", id(1),
                        widgets().withNumberOrdered(10), null, List.of()))
                .accept(new DespatchEvent(Authorization.NONE, "D-1", T3, "fragile",
                        List.of(new DespatchLine(id(1), 10, List.of()), new DespatchLine(id(3), 1, List.of()))))
                .rejectItems("D-1", id(1), List.of(new RejectedItem("scratched"), new RejectedItem(null)));
        AmendOrderLineEvent amendment = order.events().stream()
                .filter(AmendOrderLineEvent.class::isInstance).map(AmendOrderLineEvent.class::cast)
                .findFirst().orElseThrow();
        order = order.returnItems(amendment,
                List.of(new ReturnedItem(id(1), "came back after the amendment")));
        Money due = gbp("483.58");
        return order
                .accept(new InvoiceEvent(Authorization.NONE, null, "INV-1", new OrderPayment(new Payment(due)), "D-1"))
                .accept(new AcceptPaymentEvent(Authorization.NONE, null, "INV-1",
                        new OrderPayment(new Payment(due, T3, T3, LATER, LATER, card()), "Acme sales ledger",
                                "Bob card account")))
                .accept(new MakeRefundEvent(SIGNED, id(1), "INV-1",
                        new OrderPayment(new Payment(gbp("5.28"), LATER, null, null, null, new Cash()), null,
                                "Acme petty cash")))
                .accept(new CloseEvent(Authorization.NONE));
    }

    /**
     * A purchase order with dateSent, taken through open, a receipt that is assessed and partly rejected, a payment
     * by cheque, amended terms and line receiver, then cancelled with a return, another return
     * added to the cancellation afterwards, and refunded.
     */
    static Order cancelledPurchaseOrder() {
        Order order = new Order(new OrderIdentifier("po-1"), OrderKind.PURCHASE, T1, null, null, Map.of(), null,
                List.of(), List.of(), T2, null, null, List.of())
                .withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, WALK_IN)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withLine(new OrderLine(id(1), WIDGET, null, "Widget", null, 5, gbp("2"), null, BOB_RECEIVER,
                        List.of(VAT), List.of()))
                .accept(new OpenEvent(Authorization.NONE))
                .accept(new ReceiptEvent(Authorization.NONE, "DEL-1", T3,
                        List.of(new ReceiptLine(id(1), 5, false, List.of()))))
                .markAssessed("DEL-1", id(1))
                .rejectItems("DEL-1", id(1), List.of(new RejectedItem("dented")))
                .accept(new MakePaymentEvent(Authorization.NONE, id(1), null,
                        new OrderPayment(new Payment(gbp("11.75"), T3, null, null, null, check()))))
                .accept(new AmendTermsAndConditionsEvent(SIGNED, "agreed by phone", "net 60", null))
                .accept(new AmendPartySummaryEvent(Authorization.NONE, "Carol takes delivery",
                        PartySummaryRoleInOrder.ORDER_LINE_RECEIVER, id(1), null, CAROL_RECEIVER, null, null))
                .accept(new AmendPartySummaryEvent(Authorization.NONE, null, PartySummaryRoleInOrder.SALES_AGENT, null,
                        ALICE, null, null, null))
                .accept(new CancelEvent(SIGNED, "supplier closing down",
                        List.of(new ReturnedItem(id(1), "unopened"), new ReturnedItem(id(1), null))));
        order = order.returnItems((CancelEvent) order.events().getLast(),
                List.of(new ReturnedItem(id(1), "arrived after the cancellation")));
        return order.accept(new AcceptRefundEvent(Authorization.NONE, null, null,
                new OrderPayment(new Payment(gbp("11.75"), LATER, LATER, null, null,
                        new PaymentCard("Mastercard", "5500000000000004", "ACME LTD",
                                Instant.parse("2029-01-31T00:00:00Z"), "1 Factory Lane", null, null,
                                new DebitAccount(gbp("500")))))));
    }

    /** One event of every kind, each with as many fields filled as it takes. */
    static List<OrderEvent> everyKindOfEvent() {
        return List.of(
                new OpenEvent(SIGNED),
                new CloseEvent(Authorization.NONE),
                new CancelEvent(SIGNED, "no longer needed", List.of(new ReturnedItem(id(1), "wrong colour"))),
                new AmendOrderLineEvent(SIGNED, "more widgets", id(1), widgets().withNumberOrdered(20), widgets(),
                        List.of(new ReturnedItem(id(1), null))),
                new AmendOrderLineEvent(Authorization.NONE, null, null, sofa(), null, List.of()),
                new AmendOrderLineEvent(Authorization.NONE, null, id(3), null, sofa(), List.of()),
                new AmendPartySummaryEvent(SIGNED, "new agent", PartySummaryRoleInOrder.SALES_AGENT, null, ALICE,
                        null, WALK_IN, null),
                new AmendPartySummaryEvent(Authorization.NONE, null, PartySummaryRoleInOrder.ORDER_LINE_RECEIVER,
                        id(1), null, CAROL_RECEIVER, null, BOB_RECEIVER),
                new AmendTermsAndConditionsEvent(SIGNED, "renegotiated", "net 60", "net 30"),
                new DespatchEvent(SIGNED, "D-1", T3, "fragile", List.of(
                        new DespatchLine(id(1), 3, List.of(new RejectedItem("scratched"), new RejectedItem(null))),
                        new DespatchLine(id(3), 1, List.of()))),
                new ReceiptEvent(SIGNED, "DEL-1", LATER, List.of(
                        new ReceiptLine(id(1), 5, true, List.of(new RejectedItem("dented"))),
                        new ReceiptLine(id(3), 1, false, List.of()))),
                new InvoiceEvent(SIGNED, id(1), "INV-1", new OrderPayment(new Payment(gbp("31.725"))), "D-1"),
                new MakePaymentEvent(Authorization.NONE, null, null,
                        new OrderPayment(new Payment(gbp("10.00"), T2, T3, T1, LATER, check()), "Acme sales ledger",
                                "Bob current account")),
                new AcceptRefundEvent(Authorization.NONE, id(3), "INV-2",
                        new OrderPayment(new Payment(gbp("1"), null, null, null, null, new Cash()), "Bob wallet", null)),
                new AcceptPaymentEvent(SIGNED, null, "INV-1",
                        new OrderPayment(new Payment(gbp("31.73"), T3, T3, null, null, card()))),
                new MakeRefundEvent(Authorization.NONE, id(1), null,
                        new OrderPayment(new Payment(gbp("0.50"), T3, null, null, null, new PaymentCard("Amex",
                                "378282246310005", "B JONES", LATER, "2 Mill Road", null, null, null)))),
                new DiscountEvent(SIGNED, List.of(new MonetaryDiscount(gbp("5.00"), "goodwill"),
                        new PercentageDiscount(new BigDecimal("12.50"), "trade customer")), true),
                new DiscountEvent(new Authorization(List.of(), LATER),
                        List.of(new MonetaryDiscount(gbp("5.00"), "goodwill")), false));
    }
}
