package dev.archetypes.example.spring.web;

import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.inventory.RestockPolicy;
import dev.archetypes.order.OrderManager;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A product's stock as the API shows it (Phase 16, §8.2–8.5): whether it is tracked, what is available, reserved and
 * on order, whether it needs restocking, the instances in stock and the requests waiting for it.
 */
record StockView(
        boolean tracked,
        int available,
        int reserved,
        int onOrder,
        boolean needsRestock,
        Integer reorderLevel,
        List<Instance> instances,
        List<Waiting> waitingList) {

    /** The caller fact the restock rule weighs: available plus on order (the rule language can't add). */
    static final String COVER = "cover";

    /** The restock context's fact for the level below which the stock needs reordering, if the business set one. */
    static final String REORDER_LEVEL = "reorderLevel";

    record Instance(String serial, String status) {}

    record Waiting(String requestId, String requester, int number, Instant received) {}

    static StockView of(Inventory inventory, OrderManager orders, ProductIdentifier product) {
        Optional<InventoryEntry> entry = inventory.findInventoryEntry(product);
        if (entry.isEmpty()) {
            return new StockView(false, 0, 0, 0, false, null, List.of(), List.of());
        }
        int available = inventory.numberAvailable(product);
        int onOrder = inventory.quantityOnOrder(product, orders);
        RuleContext cover = RuleContext.named("cover of " + product.identifier())
                .withVariable(COVER, BigDecimal.valueOf((long) available + onOrder));
        RestockPolicy restock = entry.get().restockPolicy();
        Integer reorderLevel = restock == null ? null : restock.restockContext().findElement(REORDER_LEVEL)
                .filter(NumberVariable.class::isInstance)
                .map(element -> ((NumberVariable) element).value().intValue())
                .orElse(null);
        List<Instance> instances = inventory.productInstances(product).stream()
                .map(ProductInstance::serialNumber)
                .map(serial -> new Instance(serial.identifier(), inventory.reservationStatus(serial).name()))
                .toList();
        List<Waiting> waiting = inventory.waitingList().stream()
                .filter(request -> request.product().equals(product))
                .map(StockView::waiting)
                .toList();
        return new StockView(true, available, inventory.numberReserved(product), onOrder,
                inventory.needsRestock(product, cover, orders), reorderLevel, instances, waiting);
    }

    private static Waiting waiting(ReservationRequest request) {
        return new Waiting(request.id().identifier(), request.requester().name(), request.numberRequested(),
                request.dateReceived());
    }
}
