package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.BOB;
import static dev.archetypes.order.Fixtures.CAROL;
import static dev.archetypes.order.Fixtures.CAROL_RECEIVER;
import static dev.archetypes.order.Fixtures.EVE;
import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.VAT;
import static dev.archetypes.order.Fixtures.WIDGET;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.open;
import static dev.archetypes.order.Fixtures.ready;
import static dev.archetypes.order.Fixtures.summary;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.money.Cash;
import dev.archetypes.money.Payment;
import dev.archetypes.partyrelationship.PartySummary;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AmendEventTest {

    private static final Authorization NONE = Authorization.NONE;

    private static Order fourLines() {
        return open(OrderKind.SALES, line(1, 1, "10"), line(2, 2, "10"), line(3, 3, "10"), line(4, 4, "10"));
    }

    private static <E extends OrderEvent> E last(Order order, Class<E> type) {
        return type.cast(order.events().getLast());
    }

    private static OrderLine withReceiver(OrderLine line, DeliveryReceiver receiver) {
        return new OrderLine(line.id(), line.productType(), line.serialNumber(), line.description(), line.comment(),
                line.numberOrdered(), line.unitPrice(), line.expectedDeliveryDate(), receiver, line.taxes(),
                line.charges());
    }

    private static AmendPartySummaryEvent amendLineReceiver(OrderLineIdentifier line, DeliveryReceiver receiver) {
        return new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.ORDER_LINE_RECEIVER, line, null,
                receiver, null, null);
    }

    private static AmendPartySummaryEvent amendParty(PartySummaryRoleInOrder role, PartySummary summary) {
        return new AmendPartySummaryEvent(NONE, "agent changed", role, null, summary, null, null, null);
    }

    @Test
    @DisplayName("§9.14 replacing a line keeps its place and records the original")
    void replaceLine() {
        Order order = fourLines();
        OrderLine two = order.line(id(2)).orElseThrow();
        Order amended = order.accept(new AmendOrderLineEvent(NONE, "price agreed", id(2), line(5, 2, "9"), null,
                List.of()));

        assertThat(amended.lines()).extracting(OrderLine::id).containsExactly(id(1), id(5), id(3), id(4));
        AmendOrderLineEvent recorded = last(amended, AmendOrderLineEvent.class);
        assertThat(recorded.originalOrderLine()).isEqualTo(two);
        assertThat(recorded.newOrderLine()).isEqualTo(line(5, 2, "9"));
        assertThat(recorded.reason()).isEqualTo("price agreed");
        assertThat(amended.status()).isEqualTo(OrderStatus.OPEN);
        assertThatThrownBy(() -> order.accept(new AmendOrderLineEvent(NONE, null, id(9), line(5, 1, "1"), null,
                List.of())))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> order.accept(new AmendOrderLineEvent(NONE, null, id(2), line(3, 1, "1"), null,
                List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.14 adding and deleting lines")
    void addAndDeleteLines() {
        Order order = fourLines();
        Order added = order.accept(new AmendOrderLineEvent(NONE, null, null, line(5, 1, "10"), null, List.of()));
        Order deleted = order.accept(new AmendOrderLineEvent(NONE, null, id(2), null, null, List.of()));
        Order single = open(OrderKind.SALES, line(1, 1, "10"));

        assertThat(added.lines()).extracting(OrderLine::id).containsExactly(id(1), id(2), id(3), id(4), id(5));
        assertThat(last(added, AmendOrderLineEvent.class).originalOrderLine()).isNull();
        assertThat(deleted.lines()).extracting(OrderLine::id).containsExactly(id(1), id(3), id(4));
        assertThat(last(deleted, AmendOrderLineEvent.class).originalOrderLine())
                .isEqualTo(order.line(id(2)).orElseThrow());
        assertThatThrownBy(() -> single.accept(new AmendOrderLineEvent(NONE, null, id(1), null, null, List.of())))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.12");
        assertThatThrownBy(() -> new AmendOrderLineEvent(NONE, null, null, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.15 the six party-summary amendments")
    void partySummaryAmendments() {
        Order order = fourLines();
        Order lineReceiverAdded = order.accept(amendLineReceiver(id(2), CAROL_RECEIVER));
        DeliveryReceiver dave = new DeliveryReceiver(summary("dave", "Dave Brown"), null);
        Order lineReceiverReplaced = lineReceiverAdded.accept(amendLineReceiver(id(2), dave));
        Order lineReceiverDeleted = lineReceiverReplaced.accept(amendLineReceiver(id(2), null));

        assertThat(lineReceiverAdded.line(id(2)).orElseThrow().receiver()).isEqualTo(CAROL_RECEIVER);
        assertThat(last(lineReceiverAdded, AmendPartySummaryEvent.class).originalReceiver()).isNull();
        assertThat(lineReceiverReplaced.line(id(2)).orElseThrow().receiver()).isEqualTo(dave);
        assertThat(last(lineReceiverReplaced, AmendPartySummaryEvent.class).originalReceiver())
                .isEqualTo(CAROL_RECEIVER);
        assertThat(lineReceiverDeleted.line(id(2)).orElseThrow().receiver()).isNull();
        assertThat(last(lineReceiverDeleted, AmendPartySummaryEvent.class).originalReceiver()).isEqualTo(dave);

        Order agentAdded = order.accept(amendParty(PartySummaryRoleInOrder.SALES_AGENT, CAROL));
        Order agentReplaced = agentAdded.accept(amendParty(PartySummaryRoleInOrder.SALES_AGENT, EVE));
        Order agentDeleted = agentReplaced.accept(amendParty(PartySummaryRoleInOrder.SALES_AGENT, null));

        assertThat(agentAdded.parties()).containsEntry(PartySummaryRoleInOrder.SALES_AGENT, CAROL);
        assertThat(last(agentAdded, AmendPartySummaryEvent.class).originalSummary()).isNull();
        assertThat(agentReplaced.parties()).containsEntry(PartySummaryRoleInOrder.SALES_AGENT, EVE);
        assertThat(last(agentReplaced, AmendPartySummaryEvent.class).originalSummary()).isEqualTo(CAROL);
        assertThat(agentDeleted.parties()).doesNotContainKey(PartySummaryRoleInOrder.SALES_AGENT);
        assertThat(last(agentDeleted, AmendPartySummaryEvent.class).originalSummary()).isEqualTo(EVE);

        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.SALES_AGENT, id(1),
                CAROL, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.ORDER_RECEIVER,
                null, CAROL, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.VENDOR, null, null,
                CAROL_RECEIVER, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.ORDER_RECEIVER,
                null, null, null, CAROL, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.15 ORDER_RECEIVER takes a DeliveryReceiver, not a PartySummary");
        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.VENDOR, null, null,
                null, null, CAROL_RECEIVER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("§9.15 VENDOR takes a PartySummary, not a DeliveryReceiver");
        assertThatThrownBy(() -> new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.ORDER_LINE_RECEIVER,
                null, null, CAROL_RECEIVER, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order.accept(amendParty(PartySummaryRoleInOrder.PURCHASER, null)))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.12");
        assertThatThrownBy(() -> order.accept(amendLineReceiver(id(9), CAROL_RECEIVER)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> order.accept(amendParty(PartySummaryRoleInOrder.SALES_AGENT, null)))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.15 the order receiver can go only when every line has its own")
    void orderReceiver() {
        Order order = fourLines();
        AmendPartySummaryEvent removeReceiver = new AmendPartySummaryEvent(NONE, null,
                PartySummaryRoleInOrder.ORDER_RECEIVER, null, null, null, null, null);
        Order onlyOwnReceivers = open(OrderKind.SALES, withReceiver(line(1, 1, "10"), CAROL_RECEIVER));
        Order replaced = order.accept(new AmendPartySummaryEvent(NONE, null, PartySummaryRoleInOrder.ORDER_RECEIVER,
                null, null, CAROL_RECEIVER, null, null));

        assertThat(replaced.orderReceiver()).isEqualTo(CAROL_RECEIVER);
        assertThat(last(replaced, AmendPartySummaryEvent.class).originalReceiver()).isEqualTo(order.orderReceiver());
        assertThatThrownBy(() -> order.accept(removeReceiver))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.12");
        assertThat(onlyOwnReceivers.accept(removeReceiver).orderReceiver()).isNull();
    }

    @Test
    @DisplayName("§9.16 amending terms keeps the old ones")
    void terms() {
        Order order = fourLines();
        Order added = order.accept(new AmendTermsAndConditionsEvent(NONE, null, "delivery within 28 days", null));
        Order changed = added.accept(new AmendTermsAndConditionsEvent(NONE, "agreed", "delivery within 30 days",
                null));
        Order deleted = changed.accept(new AmendTermsAndConditionsEvent(NONE, null, null, null));

        assertThat(added.termsAndConditions()).isEqualTo("delivery within 28 days");
        assertThat(last(added, AmendTermsAndConditionsEvent.class).oldTermsAndConditions()).isNull();
        assertThat(changed.termsAndConditions()).isEqualTo("delivery within 30 days");
        assertThat(last(changed, AmendTermsAndConditionsEvent.class).oldTermsAndConditions())
                .isEqualTo("delivery within 28 days");
        assertThat(deleted.termsAndConditions()).isNull();
        assertThat(last(deleted, AmendTermsAndConditionsEvent.class).oldTermsAndConditions())
                .isEqualTo("delivery within 30 days");
    }

    @Test
    @DisplayName("§9.13 amendments need an open order")
    void amendmentsNeedOpen() {
        Order ready = ready(OrderKind.SALES, line(1, 1, "10"));
        Order closed = ready.accept(new OpenEvent(NONE)).accept(new CloseEvent(NONE));
        Order cancelled = ready.accept(new OpenEvent(NONE)).accept(new CancelEvent(NONE, "changed mind", List.of()));
        List<OrderEvent> amendments = List.of(
                new AmendOrderLineEvent(NONE, null, null, line(5, 1, "10"), null, List.of()),
                amendParty(PartySummaryRoleInOrder.SALES_AGENT, CAROL),
                new AmendTermsAndConditionsEvent(NONE, null, "none", null));

        for (OrderEvent amendment : amendments) {
            assertThatThrownBy(() -> ready.accept(amendment))
                    .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
            assertThatThrownBy(() -> closed.accept(amendment))
                    .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
            assertThatThrownBy(() -> cancelled.accept(amendment))
                    .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§9.13");
        }
    }

    @Test
    @DisplayName("§9.5 a deleted line's identifier isn't given to a new line")
    void deletedIdentifierNotReused() {
        Order despatched = fourLines().accept(new DespatchEvent(NONE, "D-1", T2, null,
                List.of(new DespatchLine(id(4), 2, List.of()))));
        Order deleted = despatched.accept(new AmendOrderLineEvent(NONE, null, id(4), null, null, List.of()));

        assertThatThrownBy(() -> deleted.accept(
                        new AmendOrderLineEvent(NONE, null, null, line(4, 1, "10"), null, List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("§9.5");
        assertThatThrownBy(() -> deleted.accept(
                        new AmendOrderLineEvent(NONE, null, id(3), line(4, 1, "10"), null, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        Order replacedInPlace = despatched.accept(
                new AmendOrderLineEvent(NONE, null, id(4), line(4, 6, "10"), null, List.of()));
        assertThat(replacedInPlace.numberDespatched(id(4))).isEqualTo(2);
        assertThat(deleted.accept(new AmendOrderLineEvent(NONE, null, null, line(5, 1, "10"), null, List.of()))
                .numberDespatched(id(5))).isZero();
    }

    @Test
    @DisplayName("§9.5 identifiers the trail refers to aren't reused, whichever event refers to them")
    void identifiersInTrailNotReused() {
        Order order = open(OrderKind.PURCHASE, line(1, 5, "10"), line(2, 5, "10"), line(3, 5, "10"),
                line(4, 5, "10"), line(5, 5, "10"))
                .accept(new ReceiptEvent(NONE, "R-1", T2, List.of(new ReceiptLine(id(1), 1, false, List.of()))))
                .accept(new MakePaymentEvent(NONE, id(2), null, new OrderPayment(new Payment(gbp("10"), T2, T2, null,
                        null, new Cash()))))
                .accept(new MakePaymentEvent(NONE, null, null, new OrderPayment(new Payment(gbp("5"), T2, T2, null,
                        null, new Cash()))))
                .accept(amendLineReceiver(id(5), CAROL_RECEIVER))
                .accept(amendParty(PartySummaryRoleInOrder.SALES_AGENT, EVE))
                .accept(new AmendOrderLineEvent(NONE, null, id(3), line(6, 2, "10"), null,
                        Collections.nCopies(3, new ReturnedItem(id(3), "surplus"))))
                .accept(new AmendOrderLineEvent(NONE, null, null, line(8, 1, "10"), null, List.of()));
        for (int deleted : List.of(1, 2, 4, 5)) {
            order = order.accept(new AmendOrderLineEvent(NONE, null, id(deleted), null, null, List.of()));
        }
        Order trail = order;

        assertThat(trail.lines()).extracting(OrderLine::id).containsExactly(id(6), id(8));
        for (int reused : List.of(1, 2, 3, 4, 5, 8)) {
            assertThatThrownBy(() -> trail.accept(
                            new AmendOrderLineEvent(NONE, null, null, line(reused, 1, "10"), null, List.of())))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("§9.5 line identifier already used in this order's history: " + reused);
        }
        assertThat(trail.accept(new AmendOrderLineEvent(NONE, null, null, line(7, 1, "10"), null, List.of()))
                .lines()).extracting(OrderLine::id).containsExactly(id(6), id(8), id(7));
    }

    @Test
    @DisplayName("§9.14 surplus items go back")
    void surplusItemsGoBack() {
        Order order = open(OrderKind.SALES, line(1, 10, "10"));
        List<ReturnedItem> returned = Collections.nCopies(4, new ReturnedItem(id(1), "surplus"));
        Order amended = order.accept(new AmendOrderLineEvent(NONE, null, id(1),
                order.line(id(1)).orElseThrow().withNumberOrdered(6), null, returned));

        assertThat(amended.line(id(1)).orElseThrow().numberOrdered()).isEqualTo(6);
        assertThat(last(amended, AmendOrderLineEvent.class).returnedItems()).hasSize(4);
        assertThatThrownBy(() -> order.accept(new AmendOrderLineEvent(NONE, null, id(1), line(1, 6, "10"), null,
                List.of(new ReturnedItem(id(9), null)))))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.11 amendments may be authorized")
    void authorized() {
        Authorization signed = new Authorization(List.of(new dev.archetypes.party.PartySignature(
                new dev.archetypes.party.PartyIdentifier("manager"), T2, null, null)), T2);
        Order amended = fourLines().accept(new AmendOrderLineEvent(signed, null, null,
                new OrderLine(id(5), WIDGET, null, "Widget", null, 1, gbp("1"), null, null, List.of(VAT),
                        List.of()), null, List.of()));

        assertThat(amended.events().getLast().authorization()).isEqualTo(signed);
    }
}
