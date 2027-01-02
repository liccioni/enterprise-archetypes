package dev.archetypes.example.spring.order;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.order.OrderFixtures.ACME;
import static dev.archetypes.example.spring.order.OrderFixtures.BOB;
import static dev.archetypes.example.spring.order.OrderFixtures.CAROL;
import static dev.archetypes.example.spring.order.OrderFixtures.CAROL_RECEIVER;
import static dev.archetypes.example.spring.order.OrderFixtures.T1;
import static dev.archetypes.example.spring.order.OrderFixtures.T2;
import static dev.archetypes.example.spring.order.OrderFixtures.T3;
import static dev.archetypes.example.spring.order.OrderFixtures.VAT;
import static dev.archetypes.example.spring.order.OrderFixtures.WIDGET;
import static dev.archetypes.example.spring.order.OrderFixtures.gbp;
import static dev.archetypes.example.spring.order.OrderFixtures.id;
import static dev.archetypes.example.spring.order.OrderFixtures.line;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.money.Payment;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.MakePaymentEvent;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.ReturnedItem;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartySummary;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** The cases of the library's {@code OrderManagerTest}, against the database, plus round trips. */
@DataJpaTest
@Import({JpaOrderManager.class, CurrencyRegistry.class})
class JpaOrderManagerTest {

    private static final OpenEvent OPEN = new OpenEvent(Authorization.NONE);

    @Autowired
    OrderManager manager;

    @Autowired
    TestEntityManager entityManager;

    private static Order order(String orderId, Instant created) {
        return Order.salesOrder(new OrderIdentifier(orderId), created, "web")
                .withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, BOB)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withOrderReceiver(OrderFixtures.BOB_RECEIVER)
                .withLine(line(1, 1, "10"));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void everyFieldSurvivesTheDatabase() {
        List<Order> orders = List.of(OrderFixtures.salesDraft().withTermsAndConditions(null),
                OrderFixtures.cancelledPurchaseOrder(), OrderFixtures.receiversWithAndWithoutIdentifiers());
        orders.forEach(manager::addOrder);
        flushAndClear();

        for (Order order : orders) {
            Order back = manager.findOrder(order.id()).orElseThrow();
            assertThat(back).isEqualTo(order);
            assertSameFields(back, order);
        }
    }

    @Test
    @DisplayName("§4.8 an order's signatures keep the app's authentications through the database")
    void signaturesWithAuthenticationsSurviveTheDatabase() {
        Authorization signed = new Authorization(List.of(
                new PartySignature(new PartyIdentifier("manager"), T2, "within my limit",
                        new CertificateCheck("CN=Acme CA", "04:A1")),
                new PartySignature(new PartyIdentifier("bob"), T2, null, new PasswordCheck("bob@example.com"))), T2);
        manager.addOrder(order("o-signed", T1));
        Order opened = manager.process(new OrderIdentifier("o-signed"), new OpenEvent(signed));
        flushAndClear();

        Order back = manager.findOrder(opened.id()).orElseThrow();

        assertThat(back.events()).containsExactlyElementsOf(opened.events());
        assertThat(back.events().getFirst().authorization()).isEqualTo(signed);
    }

    @Test
    @DisplayName("an order reloaded after open, amend, despatch, payment and close reports the same state")
    void aProcessedOrderSurvivesTheDatabase() {
        Order closed = OrderFixtures.closedSalesOrder();
        Order draft = OrderFixtures.salesDraft();
        manager.addOrder(draft);
        flushAndClear();
        Order processed = draft;
        for (OrderEvent event : closed.events()) {
            processed = manager.process(draft.id(), event);
            flushAndClear();
        }

        Order back = manager.findOrder(draft.id()).orElseThrow();

        assertSameFields(back, processed);
        assertThat(back.status()).isEqualTo(OrderStatus.CLOSED);
        assertThat(back.numberOutstanding(id(1))).isZero();
        assertThat(back.total()).isEqualTo(closed.total());
        assertThat(back.amountPaid()).isEqualTo(closed.amountPaid());
        assertThat(back.balance()).isEqualTo(closed.balance());
    }

    @Test
    @DisplayName("§9.10 the manager finds orders by identifier, party role and creation date")
    void finds() {
        Order first = order("o-1", T1);
        Order second = order("o-2", T2)
                .withLine(new OrderLine(id(2), WIDGET, null, "Widget", null, 1, gbp("1"), null, CAROL_RECEIVER,
                        List.of(VAT), List.of()));
        PartySummary anonymous = new PartySummary(null, null, "Walk-in", "Shop counter", null, null);
        Order third = order("o-3", T3).withParty(PartySummaryRoleInOrder.SALES_AGENT, anonymous);
        manager.addOrder(first);
        manager.addOrder(second);
        manager.addOrder(third);
        flushAndClear();
        PartyIdentifier bob = BOB.identifier();
        PartyIdentifier carol = CAROL.identifier();

        assertThat(manager.findOrder(new OrderIdentifier("o-2"))).contains(second);
        assertThat(manager.findOrder(new OrderIdentifier("o-9"))).isEmpty();
        assertThat(manager.findOrders(bob, PartySummaryRoleInOrder.PURCHASER)).containsExactly(first, second, third);
        assertThat(manager.findOrders(bob, PartySummaryRoleInOrder.VENDOR)).isEmpty();
        assertThat(manager.findOrders(ACME.identifier(), PartySummaryRoleInOrder.VENDOR)).hasSize(3);
        assertThat(manager.findOrders(bob, PartySummaryRoleInOrder.ORDER_RECEIVER)).hasSize(3);
        assertThat(manager.findOrders(carol, PartySummaryRoleInOrder.ORDER_LINE_RECEIVER)).containsExactly(second);
        assertThat(manager.findOrders(carol, PartySummaryRoleInOrder.ORDER_RECEIVER)).isEmpty();
        assertThat(manager.findOrders(new PartyIdentifier("walk-in"), PartySummaryRoleInOrder.SALES_AGENT))
                .isEmpty();
        assertThat(manager.findOrders(ValidityPeriod.between(T1, T3))).containsExactly(first, second);
        assertThat(manager.findOrders(ValidityPeriod.from(T2))).containsExactly(second, third);
        assertThat(manager.findOrders(new ValidityPeriod(null, T2))).containsExactly(first);
        assertThat(manager.findOrders(ValidityPeriod.ALWAYS)).containsExactly(first, second, third);
        assertThatThrownBy(() -> manager.addOrder(order("o-1", T3))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.10 processing stores the new version")
    void processing() {
        OrderIdentifier oid = new OrderIdentifier("o-1");
        manager.addOrder(order("o-1", T1));
        flushAndClear();

        Order opened = manager.process(oid, OPEN);
        flushAndClear();

        assertThat(opened.status()).isEqualTo(OrderStatus.OPEN);
        assertThat(manager.findOrder(oid).orElseThrow().status()).isEqualTo(OrderStatus.OPEN);
        assertThatThrownBy(() -> manager.process(oid, OPEN)).isInstanceOf(RuleViolationException.class);
        flushAndClear();
        assertThat(manager.findOrder(oid).orElseThrow().events()).containsExactly(OPEN);
        assertThatThrownBy(() -> manager.process(new OrderIdentifier("o-9"), OPEN))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("a refused event leaves the stored order unchanged")
    void refusedEventsLeaveTheStoredOrderAlone() {
        OrderIdentifier oid = new OrderIdentifier("o-1");
        manager.addOrder(order("o-1", T1));
        manager.process(oid, OPEN);
        manager.process(oid, new DespatchEvent(Authorization.NONE, "D-1", T2, null,
                List.of(new DespatchLine(id(1), 1, List.of()))));
        flushAndClear();
        Order before = manager.findOrder(oid).orElseThrow();

        assertThatThrownBy(() -> manager.process(oid, new MakePaymentEvent(Authorization.NONE, null, null,
                new OrderPayment(new Payment(gbp("11.75"))))))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.20");
        assertThatThrownBy(() -> manager.process(oid, new DespatchEvent(Authorization.NONE, "D-1", T3, null,
                List.of(new DespatchLine(id(1), 1, List.of())))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manager.process(oid, new AcceptPaymentEvent(Authorization.NONE, id(7), null,
                new OrderPayment(new Payment(gbp("1")))))).isInstanceOf(NoSuchElementException.class);
        flushAndClear();

        Order after = manager.findOrder(oid).orElseThrow();
        assertSameFields(after, before);
        manager.process(oid, new CloseEvent(Authorization.NONE));
        flushAndClear();
        assertThat(manager.findOrder(oid).orElseThrow().status()).isEqualTo(OrderStatus.CLOSED);
    }

    @Test
    @DisplayName("§9.12 only a draft can be removed or saved")
    void drafts() {
        manager.addOrder(order("o-1", T1));
        manager.addOrder(order("o-2", T1));
        flushAndClear();
        OrderIdentifier draft = new OrderIdentifier("o-1");
        OrderIdentifier opened = new OrderIdentifier("o-2");
        Order beforeOpening = manager.findOrder(opened).orElseThrow();
        manager.process(opened, OPEN);
        flushAndClear();

        Order saved = manager.saveDraft(order("o-1", T1).withTermsAndConditions("net 30"));
        flushAndClear();

        assertThat(saved.termsAndConditions()).isEqualTo("net 30");
        assertThat(manager.findOrder(draft).orElseThrow().termsAndConditions()).isEqualTo("net 30");
        assertThatThrownBy(() -> manager.saveDraft(beforeOpening.accept(OPEN)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThatThrownBy(() -> manager.saveDraft(beforeOpening))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThatThrownBy(() -> manager.saveDraft(manager.findOrder(draft).orElseThrow().accept(OPEN)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThatThrownBy(() -> manager.saveDraft(order("o-9", T1))).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.removeOrder(opened))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.12");
        flushAndClear();
        assertThat(manager.findOrder(opened)).isPresent();
        assertThat(manager.removeOrder(draft)).isTrue();
        flushAndClear();
        assertThat(manager.findOrder(draft)).isEmpty();
        assertThat(manager.removeOrder(draft)).isFalse();
    }

    @Test
    void aDraftSavedWithDifferentLinesReplacesThem() {
        manager.addOrder(order("o-1", T1));
        flushAndClear();
        Order changed = order("o-1", T1).withoutLine(id(1)).withLine(line(2, 3, "4.00")).withLine(line(3, 1, "1"));

        manager.saveDraft(changed);
        flushAndClear();

        assertSameFields(manager.findOrder(changed.id()).orElseThrow(), changed);
    }

    @Test
    void aDraftSavedWithADifferentDateAndKindReplacesThem() {
        manager.addOrder(order("o-1", T1));
        flushAndClear();
        Order sales = order("o-1", T2);
        Order changed = Order.purchaseOrder(sales.id(), T2, "web");
        for (var party : sales.parties().entrySet()) {
            changed = changed.withParty(party.getKey(), party.getValue());
        }
        changed = changed.withOrderReceiver(sales.orderReceiver());
        for (var line : sales.lines()) {
            changed = changed.withLine(line);
        }

        manager.saveDraft(changed);
        flushAndClear();

        Order reloaded = manager.findOrder(changed.id()).orElseThrow();
        assertThat(reloaded.kind()).isEqualTo(OrderKind.PURCHASE);
        assertThat(reloaded.dateCreated()).isEqualTo(T2);
        assertThat(manager.findOrders(ValidityPeriod.between(T1, T2))).isEmpty();
        assertThat(manager.findOrders(ValidityPeriod.from(T2))).containsExactly(changed);
    }

    /** An open order {@code orderId} of {@code kind} with five widgets on line 1. */
    private static Order open(String orderId, OrderKind kind) {
        Order order = kind == OrderKind.SALES
                ? Order.salesOrder(new OrderIdentifier(orderId), T1, "web")
                : Order.purchaseOrder(new OrderIdentifier(orderId), T1, "web");
        Order sales = order(orderId, T1);
        for (var party : sales.parties().entrySet()) {
            order = order.withParty(party.getKey(), party.getValue());
        }
        return order.withOrderReceiver(sales.orderReceiver()).withLine(line(1, 5, "10")).accept(OPEN);
    }

    @Test
    @DisplayName("§9.18–9.19 rejections and assessments made after the fact survive the database")
    void deliveriesChangedAfterTheFact() {
        OrderIdentifier sold = new OrderIdentifier("o-sold");
        OrderIdentifier bought = new OrderIdentifier("o-bought");
        manager.addOrder(open("o-sold", OrderKind.SALES).accept(new DespatchEvent(Authorization.NONE, "D-1", T2, null,
                List.of(new DespatchLine(id(1), 5, List.of())))));
        manager.addOrder(open("o-bought", OrderKind.PURCHASE).accept(new ReceiptEvent(Authorization.NONE, "R-1", T2,
                List.of(new ReceiptLine(id(1), 5, false, List.of())))));
        flushAndClear();

        Order rejected = manager.rejectItems(sold, "D-1", id(1), List.of(new RejectedItem("broken")));
        manager.rejectItems(bought, "R-1", id(1), List.of(new RejectedItem("damaged")));
        flushAndClear();
        Order assessed = manager.markAssessed(bought, "R-1", id(1));
        flushAndClear();

        assertSameFields(manager.findOrder(sold).orElseThrow(), rejected);
        Order back = manager.findOrder(bought).orElseThrow();
        assertSameFields(back, assessed);
        assertThat(((ReceiptEvent) back.events().getLast()).lines().getFirst().isAssessed()).isTrue();
        assertThat(back.numberAccepted(id(1))).isEqualTo(4);
        assertThatThrownBy(() -> manager.rejectItems(sold, "D-9", id(1), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.markAssessed(bought, "R-9", id(1)))
                .isInstanceOf(NoSuchElementException.class);
        flushAndClear();
        assertSameFields(manager.findOrder(sold).orElseThrow(), rejected);
        assertSameFields(manager.findOrder(bought).orElseThrow(), assessed);
        assertThatThrownBy(() -> manager.markAssessed(new OrderIdentifier("o-9"), "R-1", id(1)))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
    }

    @Test
    @DisplayName("§9.25.4 returns added to a cancellation or amendment after the fact survive the database")
    void returnsAddedAfterTheFact() {
        OrderIdentifier cancelled = new OrderIdentifier("o-cancelled");
        OrderIdentifier amended = new OrderIdentifier("o-amended");
        manager.addOrder(open("o-cancelled", OrderKind.PURCHASE)
                .accept(new CancelEvent(Authorization.NONE, "supplier closing", List.of())));
        manager.addOrder(open("o-amended", OrderKind.SALES).accept(new AmendOrderLineEvent(Authorization.NONE,
                "fewer", id(1), line(1, 3, "10"), null, List.of())));
        flushAndClear();
        CancelEvent cancel = (CancelEvent) manager.findOrder(cancelled).orElseThrow().events().getLast();
        AmendOrderLineEvent amend = (AmendOrderLineEvent) manager.findOrder(amended).orElseThrow().events().getLast();
        ReturnedItem unwanted = new ReturnedItem(id(1), "unwanted");

        Order withReturns = manager.returnItems(cancelled, cancel, List.of(unwanted));
        Order withSurplus = manager.returnItems(amended, amend, List.of(unwanted, unwanted));
        flushAndClear();

        Order cancelledBack = manager.findOrder(cancelled).orElseThrow();
        Order amendedBack = manager.findOrder(amended).orElseThrow();
        assertSameFields(cancelledBack, withReturns);
        assertSameFields(amendedBack, withSurplus);
        assertThat(((CancelEvent) cancelledBack.events().getLast()).returnedItems()).containsExactly(unwanted);
        assertThat(((AmendOrderLineEvent) amendedBack.events().getLast()).returnedItems())
                .containsExactly(unwanted, unwanted);
        assertThatThrownBy(() -> manager.returnItems(cancelled, cancel, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.returnItems(amended, amend, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class);
        flushAndClear();
        assertSameFields(manager.findOrder(cancelled).orElseThrow(), withReturns);
        assertSameFields(manager.findOrder(amended).orElseThrow(), withSurplus);
        assertThatThrownBy(() -> manager.returnItems(new OrderIdentifier("o-9"), cancel, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
    }
}
