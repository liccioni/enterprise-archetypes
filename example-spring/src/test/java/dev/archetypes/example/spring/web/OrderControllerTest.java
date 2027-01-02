package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.money.PaymentCard;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.ChargeLine;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
class OrderControllerTest {

    private static final Instant ORDERED = Instant.parse("2026-12-04T11:00:00Z");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OrderManager orders;

    @Autowired
    CurrencyRegistry currencies;

    private final PartyIdentifier acme = PartyIdentifier.random();
    private final PartyIdentifier bob = PartyIdentifier.random();

    private Order draft() {
        PartySummary acmeSummary = new PartySummary(acme, null, "Acme Ltd", "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        PartySummary bobSummary = new PartySummary(bob, null, "Bob Jones", "2 Mill Road, Manchester",
                "0161 496 0123", null);
        PartySummary walkIn = new PartySummary(null, null, "Walk-in customer", "at the counter", null, null);
        Order order = Order.salesOrder(OrderIdentifier.random(), ORDERED, "telephone")
                .withParty(PartySummaryRoleInOrder.VENDOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, acmeSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, walkIn)
                .withParty(PartySummaryRoleInOrder.PURCHASER, bobSummary)
                .withOrderReceiver(new DeliveryReceiver(bobSummary, null));
        orders.addOrder(order);
        return order;
    }

    /** Bob's twelve widgets, opened and paid by card. */
    private Order paidOrder() {
        Money unitPrice = new Money(new BigDecimal("2.25"), currencies.currency("GBP"));
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), new ProductIdentifier("WIDGET-1"), null, "Widget",
                null, 12, unitPrice, null, null, List.of(new TaxOnLine("VAT", new BigDecimal("17.5"), null)),
                List.of());
        Order order = draft().withLine(line);
        orders.saveDraft(order);
        orders.process(order.id(), new OpenEvent(Authorization.NONE));
        Money paid = new Money(new BigDecimal("31.73"), currencies.currency("GBP"));
        PaymentCard card = new PaymentCard("Visa", "4111111111111111", "B JONES",
                Instant.parse("2028-12-31T23:59:59Z"), "2 Mill Road, Manchester", null, null, null);
        return orders.process(order.id(), new AcceptPaymentEvent(Authorization.NONE, null, null,
                new OrderPayment(new Payment(paid, ORDERED, ORDERED, null, null, card))));
    }

    @Test
    void showsAnOrderWithItsTotalsButNotItsPayments() throws Exception {
        Order order = paidOrder();

        MvcTestResult result = mvc.get().uri("/api/orders/{id}", order.id().identifier()).exchange();

        assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"id": "%3$s", "kind": "SALES", "status": "OPEN", "dateCreated": "2026-12-04T11:00:00Z",
                 "salesChannel": "telephone",
                 "parties": {"VENDOR": {"id": "%1$s", "name": "Acme Ltd"},
                             "PAYMENT_RECEIVER": {"id": "%1$s", "name": "Acme Ltd"},
                             "ORDER_INITIATOR": {"id": null, "name": "Walk-in customer"},
                             "PURCHASER": {"id": "%2$s", "name": "Bob Jones"}},
                 "lines": [{"id": "1", "productType": "WIDGET-1", "description": "Widget", "numberOrdered": 12,
                            "numberOutstanding": 12, "unitPrice": {"amount": "2.25", "currency": "GBP"},
                            "taxes": [{"type": "VAT", "rate": "17.5"}], "receiver": null}],
                 "total": {"amount": "31.725", "currency": "GBP"},
                 "amountPaid": {"amount": "31.73", "currency": "GBP"},
                 "balance": {"amount": "-0.005", "currency": "GBP"}, "stock": [], "discounts": [],
                 "discountedTotal": {"amount": "31.725", "currency": "GBP"},
                 "amountInvoiced": {"amount": "0", "currency": "GBP"}, "termsAndConditions": null,
                 "orderReceiver": {"id": "%2$s", "name": "Bob Jones"},
                 "history": [{"index": 0, "type": "Open", "summary": "Opened", "identifier": null, "lines": [], "unassessed": []},
                             {"index": 1, "type": "AcceptPayment", "summary": "Payment of £31.73 accepted by card (Visa •••• 1111)",
                              "identifier": null, "lines": [], "unassessed": []}],
                 "converted": null}
                """.formatted(acme.identifier(), bob.identifier(), order.id().identifier()));
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("4111", "cardNumber", "B JONES", "Mill Road", "0161", "acme.example");
    }

    @Test
    void aDraftWithNoLinesHasNoTotalsYet() {
        Order order = draft();

        assertThat(mvc.get().uri("/api/orders/{id}", order.id().identifier())).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("""
                        {"status": "INITIALIZING", "lines": [], "total": null, "amountPaid": null, "balance": null}
                        """);
    }

    @Test
    void aDraftWithOnlyAChargeHasTotals() {
        Money delivery = new Money(new BigDecimal("4.95"), currencies.currency("GBP"));
        Order order = orders.saveDraft(draft().withChargeLine(new ChargeLine(OrderLineIdentifier.of(1), delivery,
                "delivery", null, List.of(new TaxOnLine("VAT", BigDecimal.ZERO, null)))));

        assertThat(mvc.get().uri("/api/orders/{id}", order.id().identifier())).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("""
                        {"lines": [], "total": {"amount": "4.95"}, "amountPaid": {"amount": "0"},
                         "balance": {"amount": "4.95"}}
                        """);
    }

    @Test
    void anUnknownOrderIsNotFound() {
        assertThat(mvc.get().uri("/api/orders/{id}", "no-such-order")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aMalformedIdentifierIsABadRequest() {
        assertThat(mvc.get().uri("/api/orders/{id}", "not an id!")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void findsAPartysOrdersByRole() {
        Order order = paidOrder();

        assertThat(mvc.get().uri("/api/parties/{id}/orders", bob.identifier()).param("role", "PURCHASER"))
                .hasStatusOk().bodyJson().extractingPath("$[*].id").isEqualTo(List.of(order.id().identifier()));
        assertThat(mvc.get().uri("/api/parties/{id}/orders", bob.identifier()).param("role", "VENDOR"))
                .hasStatusOk().bodyJson().extractingPath("$").asArray().isEmpty();
    }

    @Test
    void anUnknownRoleIsABadRequest() {
        assertThat(mvc.get().uri("/api/parties/{id}/orders", bob.identifier()).param("role", "BUTLER"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/parties/{id}/orders", bob.identifier())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/parties/{id}/orders", "not an id!").param("role", "PURCHASER"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }
}
