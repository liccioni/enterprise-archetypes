package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.BOB;
import static dev.archetypes.order.Fixtures.BOB_RECEIVER;
import static dev.archetypes.order.Fixtures.CAROL_RECEIVER;
import static dev.archetypes.order.Fixtures.T1;
import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.VAT;
import static dev.archetypes.order.Fixtures.WIDGET;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.open;
import static dev.archetypes.order.Fixtures.ready;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderLifecycleTest {

    private static final OpenEvent OPEN = new OpenEvent(Authorization.NONE);
    private static final CloseEvent CLOSE = new CloseEvent(Authorization.NONE);
    private static final CancelEvent CANCEL = new CancelEvent(Authorization.NONE, "customer changed mind", List.of());

    private static void refused(ThrowingCallable call, String section) {
        assertThatThrownBy(call).isInstanceOf(RuleViolationException.class).hasMessageStartingWith(section);
    }

    private static Order withoutRole(Order order, PartySummaryRoleInOrder role) {
        Map<PartySummaryRoleInOrder, dev.archetypes.partyrelationship.PartySummary> parties =
                new EnumMap<>(order.parties());
        parties.remove(role);
        return new Order(order.id(), order.kind(), order.dateCreated(), order.salesChannel(),
                order.termsAndConditions(), parties, order.orderReceiver(), order.lines(), order.charges(),
                order.dateSent(), order.datePurchaseOrderReceived(), order.customerPurchaseOrderReference(),
                order.events());
    }

    @Test
    @DisplayName("§9.12 opening needs lines, the four mandatory roles and a receiver for every line")
    void openingNeedsCompleteness() {
        Order ready = ready(OrderKind.SALES, line(1, 1, "10"));
        OrderLine ownReceiver = new OrderLine(id(2), WIDGET, null, "Widget", null, 1, gbp("1"), null,
                CAROL_RECEIVER, List.of(VAT), List.of());

        assertThat(ready.accept(OPEN).status()).isEqualTo(OrderStatus.OPEN);
        refused(() -> ready(OrderKind.SALES).accept(OPEN), "§9.12");
        for (PartySummaryRoleInOrder role : List.of(PartySummaryRoleInOrder.VENDOR,
                PartySummaryRoleInOrder.PAYMENT_RECEIVER, PartySummaryRoleInOrder.ORDER_INITIATOR,
                PartySummaryRoleInOrder.PURCHASER)) {
            refused(() -> withoutRole(ready, role).accept(OPEN), "§9.12");
        }
        Order noOrderReceiver = new Order(ready.id(), ready.kind(), ready.dateCreated(), null, null, ready.parties(),
                null, List.of(ownReceiver), List.of(), null, null, null, List.of());
        assertThat(noOrderReceiver.accept(OPEN).status()).isEqualTo(OrderStatus.OPEN);
        refused(() -> noOrderReceiver.withLine(line(3, 1, "1")).accept(OPEN), "§9.12");
    }

    @Test
    @DisplayName("§9.12 status follows the lifecycle events")
    void statusFollowsEvents() {
        Order ready = ready(OrderKind.SALES, line(1, 1, "10"));
        Order cancelled = ready.accept(OPEN).accept(CANCEL);

        assertThat(ready.status()).isEqualTo(OrderStatus.INITIALIZING);
        assertThat(ready.accept(OPEN).status()).isEqualTo(OrderStatus.OPEN);
        assertThat(ready.accept(OPEN).accept(CLOSE).status()).isEqualTo(OrderStatus.CLOSED);
        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.events()).containsExactly(OPEN, CANCEL);
    }

    @Test
    @DisplayName("§9.12 each lifecycle event happens once, in order")
    void lifecycleOnce() {
        Order ready = ready(OrderKind.SALES, line(1, 1, "10"));
        Order open = ready.accept(OPEN);
        Order closed = open.accept(CLOSE);
        Order cancelled = open.accept(CANCEL);

        refused(() -> open.accept(OPEN), "§9.12");
        refused(() -> ready.accept(CLOSE), "§9.12");
        refused(() -> ready.accept(CANCEL), "§9.12");
        for (OrderEvent event : List.of(OPEN, CLOSE, CANCEL)) {
            refused(() -> closed.accept(event), "§9.12");
            refused(() -> cancelled.accept(event), "§9.12");
        }
        assertThat(closed.events()).containsExactly(OPEN, CLOSE);
        assertThat(closed.status()).isEqualTo(OrderStatus.CLOSED);
    }

    @Test
    @DisplayName("§9.12 a cancellation may send items back")
    void cancelReturnsItems() {
        Order open = open(OrderKind.SALES, line(1, 2, "10"));
        CancelEvent cancel = new CancelEvent(Authorization.NONE, null,
                List.of(new ReturnedItem(id(1), "unwanted"), new ReturnedItem(id(1), null)));

        assertThat(((CancelEvent) open.accept(cancel).events().getLast()).returnedItems()).hasSize(2);
        assertThatThrownBy(() -> open.accept(new CancelEvent(Authorization.NONE, null,
                List.of(new ReturnedItem(id(9), null)))))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.13 an open order is no longer assembled directly")
    void noDirectEditsOnceOpen() {
        Order open = open(OrderKind.SALES, line(1, 1, "10"));

        refused(() -> open.withLine(line(2, 1, "10")), "§9.13");
        refused(() -> open.withoutLine(id(1)), "§9.13");
        refused(() -> open.withChargeLine(new ChargeLine(id(2), gbp("1"), "Delivery", null, List.of(VAT))),
                "§9.13");
        refused(() -> open.withParty(PartySummaryRoleInOrder.SALES_AGENT, BOB), "§9.13");
        refused(() -> open.withOrderReceiver(BOB_RECEIVER), "§9.13");
        refused(() -> open.withTermsAndConditions("none"), "§9.13");
    }

    @Test
    @DisplayName("§9.30.2 a requisition opens with its approvals")
    void requisitionApprovals() {
        PartySignature manager = new PartySignature(new PartyIdentifier("manager"), T2, "approved", null);
        OpenEvent approved = new OpenEvent(new Authorization(List.of(manager), T2));
        Order open = ready(OrderKind.PURCHASE, line(1, 1, "10")).accept(approved);

        assertThat(open.events().getFirst().authorization().signatures()).containsExactly(manager);
        assertThat(open.events().getFirst().authorization().dateAuthorized()).isEqualTo(T2);
        assertThat(Authorization.NONE.signatures()).isEmpty();
        assertThatThrownBy(() -> new Authorization(List.of(manager), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OpenEvent(null))
                .isInstanceOf(NullPointerException.class).hasMessage("authorization");
    }

    @Test
    @DisplayName("§9.3 an order has identity: its versions are equal and its lists are copies")
    void identity() {
        Order ready = ready(OrderKind.SALES, line(1, 1, "10"));
        Order open = ready.accept(OPEN);
        List<OrderEvent> events = new ArrayList<>(List.of(OPEN));
        Order built = new Order(ready.id(), ready.kind(), T1, null, null, ready.parties(), ready.orderReceiver(),
                ready.lines(), List.of(), null, null, null, events);
        events.add(CLOSE);

        assertThat(open).isEqualTo(ready).hasSameHashCodeAs(ready);
        assertThat(built.events()).containsExactly(OPEN);
        assertThatThrownBy(() -> open.events().add(CLOSE)).isInstanceOf(UnsupportedOperationException.class);
        assertThat(ready.events()).isEmpty();
    }
}
