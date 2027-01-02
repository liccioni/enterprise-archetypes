package dev.archetypes.example.spring.inventory;

import static dev.archetypes.example.spring.inventory.InventoryFixtures.BOB;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.CAROL;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.GBP;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T1;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T2;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T3;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T4;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.WIDGET;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.WINE;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.stock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.testing.Reloading;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.inventory.RestockPolicy;
import dev.archetypes.money.Money;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.InMemoryOrderManager;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * The cases of the library's {@code PurchaseOrdersTest} (purchase-order links and restocking, §8.5), against the
 * database, every call reloading through {@link Reloading}. Orders stay in the library's in-memory order manager:
 * the inventory keeps only their identifiers.
 */
@DataJpaTest
@Import({JpaInventory.class, CurrencyRegistry.class, CapacityManagers.class})
class JpaInventoryPurchaseOrdersTest {

    @Autowired
    Inventory jpaInventory;

    @Autowired
    TestEntityManager entityManager;

    private Inventory inventory;

    @BeforeEach
    void reloadEveryCall() {
        inventory = Reloading.everyCall(Inventory.class, jpaInventory, entityManager);
    }


    private static final TaxOnLine VAT = new TaxOnLine("VAT", new BigDecimal("17.5"), null);

    private final OrderManager orders = new InMemoryOrderManager();

    /** A line ordering {@code number} of {@code type}, expected at {@code expected} (nullable). */
    private static OrderLine line(int sequence, ProductType type, int number, Instant expected) {
        return new OrderLine(OrderLineIdentifier.of(sequence), type.id(), null, type.name(), null, number,
                new Money(BigDecimal.ONE, GBP), expected, null, List.of(VAT), List.of());
    }

    /** An INITIALIZING purchase order with the four mandatory roles and {@code lines}. */
    private static Order draft(String id, OrderLine... lines) {
        Order order = Order.purchaseOrder(new OrderIdentifier(id), T1, null)
                .withParty(PartySummaryRoleInOrder.VENDOR, CAROL)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, CAROL)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, BOB)
                .withParty(PartySummaryRoleInOrder.PURCHASER, BOB)
                .withOrderReceiver(new DeliveryReceiver(BOB, null));
        for (OrderLine line : lines) {
            order = order.withLine(line);
        }
        return order;
    }

    /** Keeps {@code draft} in the order manager, opens it there and links it to the inventory. */
    private Order placed(Order draft) {
        orders.addOrder(draft);
        Order open = orders.process(draft.id(), new OpenEvent(Authorization.NONE));
        inventory.addPurchaseOrder(open);
        return open;
    }

    private Order receive(Order order, String delivery, int lineSequence, int number, int rejected) {
        List<RejectedItem> rejects = IntStream.range(0, rejected)
                .mapToObj(n -> new RejectedItem("damaged")).toList();
        return orders.process(order.id(), new ReceiptEvent(Authorization.NONE, delivery, T2,
                List.of(new ReceiptLine(OrderLineIdentifier.of(lineSequence), number, true, rejects))));
    }

    @Test
    @DisplayName("§8.5 a purchase order is linked to the entry of each product type it orders")
    void purchaseOrderLinked() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.addInventoryEntry(new InventoryEntry(WINE));
        Order both = draft("po-1", line(1, WIDGET, 10, null), line(2, WINE, 6, null));
        Order widgets = draft("po-2", line(1, WIDGET, 5, null));
        inventory.addPurchaseOrder(both);
        inventory.addPurchaseOrder(widgets);
        inventory.addPurchaseOrder(both);

        assertThat(inventory.purchaseOrders(WIDGET.id())).containsExactly(both.id(), widgets.id());
        assertThat(inventory.purchaseOrders(WINE.id())).containsExactly(both.id());
        assertThat(inventory.purchaseOrders(new ProductIdentifier("unknown"))).isEmpty();
    }

    @Test
    @DisplayName("§8.5 only purchase orders for stocked product types are linked")
    void onlyPurchaseOrdersForEntries() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        Order sales = Order.salesOrder(new OrderIdentifier("so-1"), T1, null).withLine(line(1, WIDGET, 1, null));
        assertThatThrownBy(() -> inventory.addPurchaseOrder(sales))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§8.5")
                .hasMessageContaining("so-1");
        Order wine = draft("po-1", line(1, WINE, 6, null));
        assertThatThrownBy(() -> inventory.addPurchaseOrder(wine))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("po-1");
        assertThat(inventory.findInventoryEntry(WINE.id())).isEmpty();
        assertThat(inventory.purchaseOrders(WIDGET.id())).isEmpty();
        assertThatThrownBy(() -> inventory.addPurchaseOrder(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§8.5 an amended order added again links its new product types")
    void amendedOrderAddedAgain() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.addInventoryEntry(new InventoryEntry(WINE));
        Order widgets = draft("po-1", line(1, WIDGET, 10, null));
        inventory.addPurchaseOrder(widgets);
        assertThat(inventory.purchaseOrders(WINE.id())).isEmpty();
        inventory.addPurchaseOrder(widgets.withLine(line(2, WINE, 6, null)));
        assertThat(inventory.purchaseOrders(WINE.id())).containsExactly(widgets.id());
    }

    @Test
    @DisplayName("§8.5 removing an entry drops its purchase orders")
    void removingEntryDropsLinks() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.addPurchaseOrder(draft("po-1", line(1, WIDGET, 10, null)));
        inventory.removeInventoryEntry(WIDGET.id());
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        assertThat(inventory.purchaseOrders(WIDGET.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.5 outstanding orders are open with a line for the type not fully delivered")
    void outstandingOrders() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.addInventoryEntry(new InventoryEntry(WINE));
        Order delivered = placed(draft("po-1", line(1, WIDGET, 4, null), line(2, WINE, 6, null)));
        delivered = receive(delivered, "d-1", 1, 4, 0);
        Order partly = placed(draft("po-2", line(1, WIDGET, 10, null)));
        partly = receive(partly, "d-2", 1, 3, 0);
        Order drafted = draft("po-3", line(1, WIDGET, 10, null));
        orders.addOrder(drafted);
        inventory.addPurchaseOrder(drafted);
        Order closed = placed(draft("po-4", line(1, WIDGET, 10, null)));
        orders.process(closed.id(), new CloseEvent(Authorization.NONE));
        Order cancelled = placed(draft("po-5", line(1, WIDGET, 10, null)));
        orders.process(cancelled.id(), new CancelEvent(Authorization.NONE, null, List.of()));
        Order discarded = draft("po-6", line(1, WIDGET, 10, null));
        orders.addOrder(discarded);
        inventory.addPurchaseOrder(discarded);
        orders.removeOrder(discarded.id());

        assertThat(inventory.purchaseOrders(WIDGET.id())).hasSize(6);
        assertThat(inventory.outstandingPurchaseOrders(WIDGET.id(), orders)).containsExactly(partly);
        assertThat(inventory.outstandingPurchaseOrders(WINE.id(), orders)).containsExactly(delivered);
        assertThat(inventory.outstandingPurchaseOrders(new ProductIdentifier("unknown"), orders)).isEmpty();
    }

    @Test
    @DisplayName("§8.5 the quantity on order is what outstanding lines for the type still have to bring")
    void quantityOnOrder() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.addInventoryEntry(new InventoryEntry(WINE));
        Order first = placed(draft("po-1", line(1, WIDGET, 10, null), line(2, WINE, 6, null),
                line(3, WIDGET, 2, null)));
        receive(first, "d-1", 1, 5, 2);
        placed(draft("po-2", line(1, WIDGET, 7, null)));

        // 10 - (5 - 2 rejected) + 2 + 7: rejected items are still to come.
        assertThat(inventory.quantityOnOrder(WIDGET.id(), orders)).isEqualTo(16);
        assertThat(inventory.quantityOnOrder(WINE.id(), orders)).isEqualTo(6);
        assertThat(inventory.quantityOnOrder(new ProductIdentifier("unknown"), orders)).isZero();
    }

    @Test
    @DisplayName("§8.5 the quantity expected by a date counts lines due on or before it")
    void quantityExpectedByDate() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        Order order = placed(draft("po-1", line(1, WIDGET, 10, T2), line(2, WIDGET, 5, T3),
                line(3, WIDGET, 3, null)));
        receive(order, "d-1", 1, 4, 0);

        assertThat(inventory.quantityExpectedBy(WIDGET.id(), T1, orders)).isZero();
        assertThat(inventory.quantityExpectedBy(WIDGET.id(), T2, orders)).isEqualTo(6);
        assertThat(inventory.quantityExpectedBy(WIDGET.id(), T4, orders)).isEqualTo(11);
        assertThat(inventory.quantityOnOrder(WIDGET.id(), orders)).isEqualTo(14);
        assertThatThrownBy(() -> inventory.quantityExpectedBy(WIDGET.id(), null, orders))
                .isInstanceOf(NullPointerException.class).hasMessage("date");
        assertThatThrownBy(() -> inventory.quantityOnOrder(WIDGET.id(), null))
                .isInstanceOf(NullPointerException.class).hasMessage("orders");
    }

    // ---- needsRestock (§8.5) ----

    /** Reorder when fewer than the reorder level are available and nothing is already on order. */
    private static final RuleSet BELOW_REORDER_LEVEL = RuleSet.of("below reorder level",
            Rule.builder("low")
                    .variable(RestockPolicy.NUMBER_AVAILABLE)
                    .variable("reorderLevel")
                    .operator(Operator.LESS_THAN)
                    .build(),
            Rule.builder("none on order")
                    .variable(RestockPolicy.QUANTITY_ON_ORDER)
                    .number(0)
                    .operator(Operator.EQUAL_TO)
                    .build());

    private static final RuleContext LEVELS = RuleContext.named("widget levels")
            .withVariable("reorderLevel", BigDecimal.valueOf(10))
            .withVariable("optimalLevel", BigDecimal.valueOf(50));
    private static final RestockPolicy POLICY =
            new RestockPolicy(BELOW_REORDER_LEVEL, LEVELS);

    @Test
    @DisplayName("§8.5 the restock rules see the stock and what is on order")
    void needsRestock() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, null, POLICY));
        stock(inventory, WIDGET, 1, 12, T1);
        assertThat(inventory.needsRestock(WIDGET.id(), null, orders)).isFalse();

        inventory.makeReservation(new ReservationRequest(new ReservationIdentifier("r-1"), WIDGET.id(), T1, 3, BOB,
                List.of(BOB), null), T1);
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(9);
        assertThat(inventory.needsRestock(WIDGET.id(), null, orders)).isTrue();

        Order order = placed(draft("po-1", line(1, WIDGET, 40, null)));
        assertThat(inventory.needsRestock(WIDGET.id(), null, orders)).isFalse();
        receive(order, "d-1", 1, 40, 0);
        assertThat(inventory.needsRestock(WIDGET.id(), null, orders)).isTrue();
    }

    @Test
    @DisplayName("§8.5 the restock rules may use facts from the caller's context")
    void needsRestockWithCallerContext() {
        RestockPolicy forecast = new RestockPolicy(RuleSet.of("demand forecast",
                Rule.builder("busy season").proposition("busySeason").build()), LEVELS);
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, null, forecast));
        RuleContext busy = RuleContext.named("forecast").withProposition("busySeason", true);
        assertThat(inventory.needsRestock(WIDGET.id(), busy, orders)).isTrue();
        assertThatThrownBy(() -> inventory.needsRestock(WIDGET.id(), null, orders))
                .isInstanceOf(NoSuchElementException.class);
        RuleContext clashing = RuleContext.named("clash").withVariable("reorderLevel", BigDecimal.ONE);
        assertThatThrownBy(() -> inventory.needsRestock(WIDGET.id(), clashing, orders))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§8.5 the caller's context can't hold a fact the inventory supplies")
    void callerContextCantShadowSuppliedFacts() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, null, POLICY));
        RuleContext shadowing = RuleContext.named("shadow")
                .withVariable(RestockPolicy.NUMBER_AVAILABLE, BigDecimal.valueOf(100));
        assertThatThrownBy(() -> inventory.needsRestock(WIDGET.id(), shadowing, orders))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(RestockPolicy.NUMBER_AVAILABLE);
    }

    @Test
    @DisplayName("§8.5 an entry with no restock policy never needs restocking")
    void noPolicyNoRestock() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        assertThat(inventory.needsRestock(WIDGET.id(), null, orders)).isFalse();
        assertThatThrownBy(() -> inventory.needsRestock(WINE.id(), null, orders))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("wine");
    }
}
