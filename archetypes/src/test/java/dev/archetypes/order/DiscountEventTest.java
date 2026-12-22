package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.T1;
import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.T3;
import static dev.archetypes.order.Fixtures.eur;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.open;
import static dev.archetypes.order.Fixtures.ready;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DiscountEventTest {

    static final Discount FIVE_POUNDS = new MonetaryDiscount(gbp("5"), "goodwill");
    static final Discount TEN_PERCENT = new PercentageDiscount(BigDecimal.TEN, "trade customer");

    /** Ten widgets at £4 with 17.5% VAT: £47. */
    static Order order(OrderKind kind) {
        return open(kind, line(1, 10, "4"));
    }

    static Authorization at(Instant when) {
        return new Authorization(List.of(), when);
    }

    static DiscountEvent grant(Instant when, Discount... discounts) {
        return new DiscountEvent(at(when), List.of(discounts), true);
    }

    @Test
    @DisplayName("§9.17 a discount event records discounts against the order's total")
    void discountsTheTotal() {
        Order discounted = order(OrderKind.SALES).accept(grant(T2, TEN_PERCENT));

        assertThat(discounted.total()).isEqualTo(gbp("47"));
        assertThat(discounted.discounts()).containsExactly(TEN_PERCENT);
        assertThat(discounted.discountedTotal()).isEqualTo(gbp("42.3"));
        assertThat(discounted.balance()).isEqualTo(gbp("42.3"));
        assertThat(discounted.events().getLast()).isInstanceOf(DiscountEvent.class);
    }

    @Test
    @DisplayName("§9.17 an order without discounts keeps its total and balance")
    void noDiscounts() {
        Order order = order(OrderKind.PURCHASE);
        assertThat(order.discounts()).isEmpty();
        assertThat(order.discountedTotal()).isEqualTo(order.total());
        assertThat(order.balance()).isEqualTo(gbp("47"));
    }

    @Test
    @DisplayName("§9.17 several discounts apply in turn, each to what the last left")
    void discountsInTurn() {
        Order discounted = order(OrderKind.SALES).accept(grant(T2, FIVE_POUNDS, TEN_PERCENT));
        assertThat(discounted.discountedTotal()).isEqualTo(gbp("37.8"));
    }

    @Test
    @DisplayName("§9.17 only the event with the most recent dateAuthorized is in force, whatever the trail order")
    void mostRecentlyAuthorizedWins() {
        Order order = order(OrderKind.SALES)
                .accept(grant(T3, FIVE_POUNDS))
                .accept(grant(T2, TEN_PERCENT));

        assertThat(order.discounts()).containsExactly(FIVE_POUNDS);
        assertThat(order.discountedTotal()).isEqualTo(gbp("42"));
    }

    @Test
    @DisplayName("§9.17 of two events authorized at the same moment, the later in the trail is in force")
    void tieGoesToLaterEvent() {
        Order order = order(OrderKind.SALES).accept(grant(T2, FIVE_POUNDS)).accept(grant(T2, TEN_PERCENT));
        assertThat(order.discounts()).containsExactly(TEN_PERCENT);
    }

    @Test
    @DisplayName("§9.17 a withdrawal in force leaves no discounts, and the trail keeps the history")
    void withdrawal() {
        Order order = order(OrderKind.SALES)
                .accept(grant(T2, TEN_PERCENT))
                .accept(new DiscountEvent(at(T3), List.of(TEN_PERCENT), false));

        assertThat(order.discounts()).isEmpty();
        assertThat(order.discountedTotal()).isEqualTo(gbp("47"));
        assertThat(order.events()).filteredOn(DiscountEvent.class::isInstance).hasSize(2);
    }

    @Test
    @DisplayName("§9.17 a discount can be authorized by a party")
    void signed() {
        PartySignature manager = new PartySignature(new PartyIdentifier("manager"), T2, "approved", null);
        Order order = order(OrderKind.PURCHASE)
                .accept(new DiscountEvent(new Authorization(List.of(manager), T2), List.of(FIVE_POUNDS), true));
        assertThat(order.events().getLast().authorization().signatures()).containsExactly(manager);
    }

    @Test
    @DisplayName("§9.17 a discount event has at least one discount and a dateAuthorized")
    void eventRules() {
        assertThatThrownBy(() -> new DiscountEvent(at(T2), List.of(), true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.17");
        assertThatThrownBy(() -> new DiscountEvent(Authorization.NONE, List.of(FIVE_POUNDS), true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.17")
                .hasMessageContaining("dateAuthorized");
        assertThatThrownBy(() -> new DiscountEvent(null, List.of(FIVE_POUNDS), true))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("authorization");
        assertThatThrownBy(() -> new DiscountEvent(at(T2), null, true))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("discounts");
    }

    @Test
    @DisplayName("§9.13 discounts are given only while the order is open")
    void onlyWhileOpen() {
        assertThatThrownBy(() -> ready(OrderKind.SALES, line(1, 10, "4")).accept(grant(T1, FIVE_POUNDS)))
                .isInstanceOf(RuleViolationException.class);
        Order closed = order(OrderKind.SALES).accept(new CloseEvent(Authorization.NONE));
        assertThatThrownBy(() -> closed.accept(grant(T2, FIVE_POUNDS)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("§9.17");
    }

    @Test
    @DisplayName("§9.3 a monetary discount is in the order's currency")
    void sameCurrency() {
        assertThatThrownBy(() -> order(OrderKind.SALES).accept(grant(T2, new MonetaryDiscount(eur("5"), "x"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§9.3");
    }
}
