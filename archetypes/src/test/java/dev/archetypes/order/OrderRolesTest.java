package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.ACME;
import static dev.archetypes.order.Fixtures.BOB;
import static dev.archetypes.order.Fixtures.CAROL;
import static dev.archetypes.order.Fixtures.CAROL_RECEIVER;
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
import dev.archetypes.partyrelationship.PartySummary;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderRolesTest {

    static final PartyIdentifier BOB_ID = BOB.identifier();
    static final PartySummary WALK_IN = new PartySummary(null, null, "Walk-in", "Shop counter", null, null);

    /** A line Carol receives herself. */
    static OrderLine carolsLine() {
        return new OrderLine(id(1), WIDGET, null, "Widget", null, 1, gbp("4"), null, CAROL_RECEIVER, List.of(VAT),
                List.of());
    }

    @Test
    @DisplayName("§9.6 an order says which roles a party plays in it")
    void rolesOf() {
        Order order = ready(OrderKind.SALES, carolsLine())
                .withParty(PartySummaryRoleInOrder.SALES_AGENT, ACME);

        assertThat(order.rolesOf(BOB_ID)).containsExactly(PartySummaryRoleInOrder.ORDER_INITIATOR,
                PartySummaryRoleInOrder.PURCHASER, PartySummaryRoleInOrder.ORDER_RECEIVER);
        assertThat(order.rolesOf(CAROL.identifier())).containsExactly(PartySummaryRoleInOrder.ORDER_LINE_RECEIVER);
        assertThat(order.rolesOf(ACME.identifier())).containsExactly(PartySummaryRoleInOrder.VENDOR,
                PartySummaryRoleInOrder.SALES_AGENT, PartySummaryRoleInOrder.PAYMENT_RECEIVER);
        assertThat(order.rolesOf(new PartyIdentifier("nobody"))).isEmpty();
        assertThatThrownBy(() -> order.rolesOf(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§9.6 a party can't buy from itself: an order with it on both sides can't be opened")
    void bothSidesRefusedAtOpen() {
        Order selfSale = ready(OrderKind.SALES, line(1, 1, "4"))
                .withParty(PartySummaryRoleInOrder.VENDOR, BOB);
        assertThatThrownBy(() -> selfSale.accept(new OpenEvent(Authorization.NONE)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("§9.6")
                .hasMessageContaining("bob");

        Order agentReceives = ready(OrderKind.SALES, carolsLine())
                .withParty(PartySummaryRoleInOrder.SALES_AGENT, CAROL);
        assertThatThrownBy(() -> agentReceives.accept(new OpenEvent(Authorization.NONE)))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("§9.6");
    }

    @Test
    @DisplayName("§9.6 an amendment can't put a party on both sides")
    void bothSidesRefusedOnAmend() {
        Order order = open(OrderKind.SALES, line(1, 1, "4"));
        AmendPartySummaryEvent bobSells = new AmendPartySummaryEvent(Authorization.NONE, null,
                PartySummaryRoleInOrder.SALES_AGENT, null, BOB, null, null, null);

        assertThatThrownBy(() -> order.accept(bobSells))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("§9.6");

        AmendPartySummaryEvent acmeReceives = new AmendPartySummaryEvent(Authorization.NONE, null,
                PartySummaryRoleInOrder.ORDER_RECEIVER, null, null, new DeliveryReceiver(ACME, null), null, null);
        assertThatThrownBy(() -> order.accept(acmeReceives))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("§9.6");

        OrderLine acmesLine = new OrderLine(id(2), WIDGET, null, "Widget", null, 1, gbp("4"), null,
                new DeliveryReceiver(ACME, null), List.of(VAT), List.of());
        assertThatThrownBy(() -> order.accept(new AmendOrderLineEvent(Authorization.NONE, null, null, acmesLine,
                        null, List.of())))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("§9.6");
    }

    @Test
    @DisplayName("§9.6 summaries without an identifier can't be matched, so they never count as the same party")
    void walkInsSkipped() {
        Order order = ready(OrderKind.SALES, line(1, 1, "4"))
                .withParty(PartySummaryRoleInOrder.VENDOR, WALK_IN)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, WALK_IN)
                .accept(new OpenEvent(Authorization.NONE));

        assertThat(order.status()).isEqualTo(OrderStatus.OPEN);
        assertThat(order.events()).hasSize(1);
        assertThat(order.parties()).containsEntry(PartySummaryRoleInOrder.VENDOR, WALK_IN);
    }
}
