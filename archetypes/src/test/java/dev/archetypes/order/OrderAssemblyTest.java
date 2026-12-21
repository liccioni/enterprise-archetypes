package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.ACME;
import static dev.archetypes.order.Fixtures.BOB;
import static dev.archetypes.order.Fixtures.BOB_RECEIVER;
import static dev.archetypes.order.Fixtures.T1;
import static dev.archetypes.order.Fixtures.T2;
import static dev.archetypes.order.Fixtures.VAT;
import static dev.archetypes.order.Fixtures.ZERO_VAT;
import static dev.archetypes.order.Fixtures.eur;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static dev.archetypes.order.Fixtures.line;
import static dev.archetypes.order.Fixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.Money;
import dev.archetypes.product.ProductIdentifier;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderAssemblyTest {

    private static OrderLine zeroRated(int sequence, String product, int number, Money unitPrice) {
        return new OrderLine(id(sequence), new ProductIdentifier(product), null, product, null, number, unitPrice,
                null, null, List.of(ZERO_VAT), List.of());
    }

    @Test
    @DisplayName("§9.3 a new order is initializing and can be assembled")
    void assembly() {
        Order order = Order.purchaseOrder(new OrderIdentifier("po-1"), T1, "phone")
                .withLine(zeroRated(1, "trap", 1, usd("40.00")))
                .withLine(zeroRated(2, "bandage", 10, usd("3.00")))
                .withLine(zeroRated(3, "splint", 3, usd("10.00")))
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withOrderReceiver(BOB_RECEIVER)
                .withTermsAndConditions("payment within 30 days");

        assertThat(order.status()).isEqualTo(OrderStatus.INITIALIZING);
        assertThat(order.kind()).isEqualTo(OrderKind.PURCHASE);
        assertThat(order.lines()).extracting(OrderLine::numberOrdered).containsExactly(1, 10, 3);
        assertThat(order.total()).isEqualTo(usd("100.00"));
        assertThat(order.line(id(2))).map(OrderLine::description).contains("bandage");
        assertThat(order.line(id(9))).isEmpty();
        assertThat(order.parties()).containsEntry(PartySummaryRoleInOrder.PURCHASER, BOB);
        assertThat(order.termsAndConditions()).isEqualTo("payment within 30 days");
        assertThat(order.events()).isEmpty();
        assertThat(order.withoutLine(id(2)).lines()).extracting(OrderLine::id).containsExactly(id(1), id(3));
        assertThatThrownBy(() -> order.withoutLine(id(9))).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§9.8 an order can carry its own charges")
    void orderCharges() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null)
                .withLine(line(1, 1, "100"))
                .withChargeLine(new ChargeLine(id(2), gbp("10"), "Delivery", null, List.of(VAT)));

        assertThat(order.total()).isEqualTo(gbp("117.50").add(gbp("11.75")));
    }

    @Test
    @DisplayName("§9.5 line identifiers are unique within an order")
    void uniqueLineIdentifiers() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null).withLine(line(1, 1, "10"));
        OrderLine withCharge = new OrderLine(id(2), Fixtures.WIDGET, null, "Widget", null, 1, gbp("1"), null, null,
                List.of(VAT), List.of(new ChargeLine(id(3), gbp("1"), "Packaging", null, List.of(VAT))));
        Order charged = order.withLine(withCharge);

        assertThatThrownBy(() -> order.withLine(line(1, 2, "10"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order.withChargeLine(new ChargeLine(id(1), gbp("1"), "Delivery", null,
                List.of(VAT))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> charged.withChargeLine(new ChargeLine(id(3), gbp("1"), "Delivery", null,
                List.of(VAT))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> charged.withLine(line(3, 1, "1"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.4 kind-specific fields")
    void kindSpecificFields() {
        OrderIdentifier oid = new OrderIdentifier("o-1");
        Order purchase = new Order(oid, OrderKind.PURCHASE, T1, null, null, Map.of(), null, List.of(), List.of(),
                T2, null, null, List.of());
        Order sales = new Order(oid, OrderKind.SALES, T1, null, null, Map.of(), null, List.of(), List.of(),
                null, T2, "BOB-PO-7", List.of());

        assertThat(purchase.dateSent()).isEqualTo(T2);
        assertThat(sales.customerPurchaseOrderReference()).isEqualTo("BOB-PO-7");
        assertThatThrownBy(() -> new Order(oid, OrderKind.PURCHASE, T1, null, null, Map.of(), null, List.of(),
                List.of(), null, null, "BOB-PO-7", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Order(oid, OrderKind.PURCHASE, T1, null, null, Map.of(), null, List.of(),
                List.of(), null, T2, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Order(oid, OrderKind.SALES, T1, null, null, Map.of(), null, List.of(),
                List.of(), T2, null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.6 the parties map holds the non-receiver roles; receivers live on the order and its lines")
    void partiesMapRoles() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null);

        assertThatThrownBy(() -> order.withParty(PartySummaryRoleInOrder.ORDER_RECEIVER, BOB))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Order(new OrderIdentifier("o-1"), OrderKind.SALES, T1, null, null,
                Map.of(PartySummaryRoleInOrder.ORDER_LINE_RECEIVER, BOB), null, List.of(), List.of(), null, null,
                null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(order.withParty(PartySummaryRoleInOrder.VENDOR, ACME).withParty(PartySummaryRoleInOrder.VENDOR,
                BOB).parties()).containsEntry(PartySummaryRoleInOrder.VENDOR, BOB);
    }

    @Test
    @DisplayName("§9.3 an order's amounts are in one currency")
    void oneCurrency() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null).withLine(line(1, 1, "10"));

        assertThatThrownBy(() -> order.withLine(line(2, 1, eur("10")))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> order.withChargeLine(new ChargeLine(id(2), eur("1"), "Delivery", null,
                List.of(VAT))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.8 an order with only its own charges takes their currency")
    void chargesOnly() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null)
                .withChargeLine(new ChargeLine(id(1), gbp("10"), "Delivery", null, List.of(VAT)));

        assertThat(order.total()).isEqualTo(gbp("11.75"));
    }

    @Test
    @DisplayName("§9.3 an order is identified by its identifier")
    void identity() {
        Order order = Order.salesOrder(new OrderIdentifier("so-1"), T1, null);
        Order changed = order.withLine(line(1, 1, "10"));

        assertThat(changed).isEqualTo(order).hasSameHashCodeAs(order);
        assertThat(order).isNotEqualTo(Order.salesOrder(new OrderIdentifier("so-2"), T1, null))
                .isNotEqualTo("so-1");
    }

    @Test
    @DisplayName("§9.3 an order with no amounts has no total")
    void noTotalWithoutAmounts() {
        assertThatThrownBy(() -> Order.salesOrder(new OrderIdentifier("so-1"), T1, null).total())
                .isInstanceOf(IllegalStateException.class);
    }
}
