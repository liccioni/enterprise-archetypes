package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.ACME;
import static dev.archetypes.order.Fixtures.BOB;
import static dev.archetypes.order.Fixtures.CAROL;
import static dev.archetypes.order.Fixtures.CAROL_RECEIVER;
import static dev.archetypes.order.Fixtures.T1;
import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.T3;
import static dev.archetypes.order.Fixtures.VAT;
import static dev.archetypes.order.Fixtures.WIDGET;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderManagerTest {

    private static final OpenEvent OPEN = new OpenEvent(Authorization.NONE);

    private static Order order(String orderId, java.time.Instant created) {
        return Order.salesOrder(new OrderIdentifier(orderId), created, "web")
                .withParty(PartySummaryRoleInOrder.VENDOR, ACME)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, ACME)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, BOB)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withOrderReceiver(Fixtures.BOB_RECEIVER)
                .withLine(line(1, 1, "10"));
    }

    @Test
    @DisplayName("§9.10 the manager finds orders by identifier, party role and creation date")
    void finds() {
        OrderManager manager = new InMemoryOrderManager();
        Order first = order("o-1", T1);
        Order second = order("o-2", T2)
                .withLine(new OrderLine(id(2), WIDGET, null, "Widget", null, 1, gbp("1"), null, CAROL_RECEIVER,
                        List.of(VAT), List.of()));
        PartySummary anonymous = new PartySummary(null, null, "Walk-in", "Shop counter", null, null);
        Order third = order("o-3", T3).withParty(PartySummaryRoleInOrder.SALES_AGENT, anonymous);
        manager.addOrder(first);
        manager.addOrder(second);
        manager.addOrder(third);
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
        assertThatThrownBy(() -> manager.addOrder(order("o-1", T3))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.10 processing stores the new version")
    void processing() {
        OrderManager manager = new InMemoryOrderManager();
        OrderIdentifier oid = new OrderIdentifier("o-1");
        manager.addOrder(order("o-1", T1));

        Order opened = manager.process(oid, OPEN);

        assertThat(opened.status()).isEqualTo(OrderStatus.OPEN);
        assertThat(manager.findOrder(oid).orElseThrow().status()).isEqualTo(OrderStatus.OPEN);
        assertThatThrownBy(() -> manager.process(oid, OPEN)).isInstanceOf(RuleViolationException.class);
        assertThat(manager.findOrder(oid).orElseThrow().events()).containsExactly(OPEN);
        assertThatThrownBy(() -> manager.process(new OrderIdentifier("o-9"), OPEN))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.12 only a draft can be removed or saved")
    void drafts() {
        OrderManager manager = new InMemoryOrderManager();
        manager.addOrder(order("o-1", T1));
        manager.addOrder(order("o-2", T1));
        OrderIdentifier draft = new OrderIdentifier("o-1");
        OrderIdentifier opened = new OrderIdentifier("o-2");
        Order beforeOpening = manager.findOrder(opened).orElseThrow();
        manager.process(opened, OPEN);

        Order saved = manager.saveDraft(order("o-1", T1).withTermsAndConditions("net 30"));

        assertThat(saved.termsAndConditions()).isEqualTo("net 30");
        assertThat(manager.findOrder(draft).orElseThrow().termsAndConditions()).isEqualTo("net 30");
        assertThatThrownBy(() -> manager.saveDraft(beforeOpening.accept(OPEN)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThatThrownBy(() -> manager.saveDraft(beforeOpening))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThatThrownBy(() -> manager.saveDraft(order("o-9", T1))).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.saveDraft(order("o-1", T1).accept(OPEN)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        assertThat(manager.findOrder(draft).orElseThrow().status()).isEqualTo(OrderStatus.INITIALIZING);
        assertThatThrownBy(() -> manager.removeOrder(opened))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.12");
        assertThat(manager.findOrder(opened)).isPresent();
        assertThat(manager.removeOrder(draft)).isTrue();
        assertThat(manager.findOrder(draft)).isEmpty();
        assertThat(manager.removeOrder(draft)).isFalse();
    }

    @Test
    @DisplayName("§9.18–9.19 rejections and assessments made after the fact are stored")
    void deliveriesChangedAfterTheFact() {
        OrderManager sales = new InMemoryOrderManager();
        sales.addOrder(Fixtures.open(OrderKind.SALES, line(1, 5, "10"))
                .accept(new DespatchEvent(Authorization.NONE, "D-1", T2, null,
                        List.of(new DespatchLine(id(1), 5, List.of())))));
        OrderManager purchases = new InMemoryOrderManager();
        purchases.addOrder(Fixtures.open(OrderKind.PURCHASE, line(1, 5, "10"))
                .accept(new ReceiptEvent(Authorization.NONE, "R-1", T2,
                        List.of(new ReceiptLine(id(1), 5, false, List.of())))));
        OrderIdentifier oid = new OrderIdentifier("order-1");
        Order despatched = sales.findOrder(oid).orElseThrow();

        Order rejected = sales.rejectItems(oid, "D-1", id(1), List.of(new RejectedItem("broken")));
        Order received = purchases.rejectItems(oid, "R-1", id(1), List.of(new RejectedItem("damaged")));
        Order assessed = purchases.markAssessed(oid, "R-1", id(1));

        assertThat(rejected).isEqualTo(despatched.rejectItems("D-1", id(1), List.of(new RejectedItem("broken"))));
        assertThat(sales.findOrder(oid)).contains(rejected);
        assertThat(received.numberAccepted(id(1))).isEqualTo(4);
        assertThat(purchases.findOrder(oid)).contains(assessed);
        assertThat(((ReceiptEvent) assessed.events().getLast()).lines().getFirst().isAssessed()).isTrue();
        assertThat(assessed.numberAccepted(id(1))).isEqualTo(4);
        assertThatThrownBy(() -> sales.rejectItems(oid, "D-9", id(1), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> sales.rejectItems(oid, "D-1", id(1), java.util.Collections.nCopies(5,
                new RejectedItem(null))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> purchases.markAssessed(oid, "R-9", id(1)))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(sales.findOrder(oid)).contains(rejected);
        assertThat(purchases.findOrder(oid)).contains(assessed);
        OrderIdentifier unknown = new OrderIdentifier("o-9");
        assertThatThrownBy(() -> sales.rejectItems(unknown, "D-1", id(1), List.of(new RejectedItem(null))))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
        assertThatThrownBy(() -> purchases.markAssessed(unknown, "R-1", id(1)))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
    }

    @Test
    @DisplayName("§9.25.4 returns added to a cancellation or amendment after the fact are stored")
    void returnsAddedAfterTheFact() {
        OrderManager purchases = new InMemoryOrderManager();
        purchases.addOrder(Fixtures.open(OrderKind.PURCHASE, line(1, 5, "10"))
                .accept(new CancelEvent(Authorization.NONE, "supplier closing", List.of())));
        OrderManager sales = new InMemoryOrderManager();
        Order open = Fixtures.open(OrderKind.SALES, line(1, 10, "10"));
        sales.addOrder(open.accept(new AmendOrderLineEvent(Authorization.NONE, "fewer", id(1),
                open.line(id(1)).orElseThrow().withNumberOrdered(6), null, List.of())));
        OrderIdentifier oid = new OrderIdentifier("order-1");
        CancelEvent cancel = (CancelEvent) purchases.findOrder(oid).orElseThrow().events().getLast();
        AmendOrderLineEvent amend = (AmendOrderLineEvent) sales.findOrder(oid).orElseThrow().events().getLast();
        ReturnedItem unwanted = new ReturnedItem(id(1), "unwanted");

        Order cancelled = purchases.returnItems(oid, cancel, List.of(unwanted));
        Order amended = sales.returnItems(oid, amend, List.of(unwanted, unwanted));

        assertThat(((CancelEvent) cancelled.events().getLast()).returnedItems()).containsExactly(unwanted);
        assertThat(purchases.findOrder(oid)).contains(cancelled);
        assertThat(((AmendOrderLineEvent) amended.events().getLast()).returnedItems())
                .containsExactly(unwanted, unwanted);
        assertThat(sales.findOrder(oid)).contains(amended);
        assertThatThrownBy(() -> purchases.returnItems(oid, cancel, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> sales.returnItems(oid, amend, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> purchases.returnItems(oid, (CancelEvent) cancelled.events().getLast(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(purchases.findOrder(oid)).contains(cancelled);
        assertThat(sales.findOrder(oid)).contains(amended);
        OrderIdentifier unknown = new OrderIdentifier("o-9");
        assertThatThrownBy(() -> purchases.returnItems(unknown, cancel, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
        assertThatThrownBy(() -> sales.returnItems(unknown, amend, List.of(unwanted)))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no order o-9");
    }
}
