package dev.archetypes.example.spring.web;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.inventory.CapacityManagers;
import dev.archetypes.inventory.ReservationStatus;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A product's stock as the API shows it (Phase 16, §8.2–8.5): whether it is tracked, what is available, reserved and
 * on order, whether it needs restocking, the instances in stock and the requests waiting for it. A service (Phase 16b,
 * §8.6–8.7) counts its slots instead: available is what is on sale at the moment asked, reserved what is booked, and
 * held back what is scheduled to start later, unbooked and not yet released by the capacity manager, which {@code releasedBy}
 * describes (null: every slot is on sale); its slots have their own list.
 */
record StockView(
        boolean tracked,
        String kind,
        int available,
        int reserved,
        int onOrder,
        boolean needsRestock,
        Integer reorderLevel,
        int heldBack,
        String releasedBy,
        List<Instance> instances,
        List<Waiting> waitingList) {

    /** The caller fact the restock rule weighs: available plus on order (the rule language can't add). */
    static final String COVER = "cover";

    /** The restock context's fact for the level below which the stock needs reordering, if the business set one. */
    static final String REORDER_LEVEL = "reorderLevel";

    record Instance(String serial, String status) {}

    record Waiting(String requestId, String requester, int number, Instant received) {}

    static final String GOODS = "GOODS";
    static final String SERVICE = "SERVICE";

    /** The stock of {@code product}, with a service's slots on sale as of {@code now}. */
    static StockView of(Inventory inventory, OrderManager orders, CapacityManagers managers, ProductIdentifier product,
            Instant now) {
        Optional<InventoryEntry> entry = inventory.findInventoryEntry(product);
        if (entry.isEmpty()) {
            return new StockView(false, null, 0, 0, 0, false, null, 0, null, List.of(), List.of());
        }
        List<Waiting> waiting = inventory.waitingList().stream()
                .filter(request -> request.product().equals(product))
                .map(StockView::waiting)
                .toList();
        Optional<ServiceInventoryEntry> service = inventory.findServiceInventoryEntry(product);
        if (service.isPresent()) {
            return service(inventory, managers, service.get(), now, waiting);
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
        return new StockView(true, GOODS, available, inventory.numberReserved(product), onOrder,
                inventory.needsRestock(product, cover, orders), reorderLevel, 0, null, instances, waiting);
    }

    private static StockView service(Inventory inventory, CapacityManagers managers, ServiceInventoryEntry entry,
            Instant now,
            List<Waiting> waiting) {
        ProductIdentifier product = entry.serviceType().id();
        Set<SerialNumber> onSale = inventory.availableServiceInstances(product, ValidityPeriod.ALWAYS, now).stream()
                .map(ServiceInstance::serialNumber)
                .collect(Collectors.toSet());
        long heldBack = inventory.serviceInstances(product).stream()
                .filter(slot -> slot.status() == ServiceDeliveryStatus.SCHEDULED)
                .filter(slot -> slot.scheduledStart().isAfter(now))
                .filter(slot -> !onSale.contains(slot.serialNumber()))
                .filter(slot -> inventory.reservationStatus(slot.serialNumber()) == ReservationStatus.AVAILABLE)
                .count();
        // A manager that doesn't describe itself is named by its bean (bug #98); null when there is no manager.
        String releasedBy = entry.capacityManager() instanceof CapacityManagers.Described described
                ? described.description() : managers.nameOf(entry.capacityManager());
        return new StockView(true, SERVICE, onSale.size(), inventory.numberReserved(product), 0, false, null,
                (int) heldBack, releasedBy, List.of(), waiting);
    }

    private static Waiting waiting(ReservationRequest request) {
        return new Waiting(request.id().identifier(), request.requester().name(), request.numberRequested(),
                request.dateReceived());
    }
}
