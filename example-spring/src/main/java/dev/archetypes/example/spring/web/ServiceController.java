package dev.archetypes.example.spring.web;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.inventory.CapacityManagers;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.inventory.CapacityManager;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.order.OrderManager;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** A product's service inventory (Phase 16b, §8.6–8.7): tracking it as a service, released by a capacity manager. */
@RestController
class ServiceController {

    private final Inventory inventory;
    private final ProductCatalog catalog;
    private final OrderManager orders;
    private final CapacityManagers capacityManagers;
    private final OrderStock orderStock;

    /** How far ahead the slot list looks when not told. */
    static final Duration WINDOW = Duration.ofDays(28);

    ServiceController(Inventory inventory, ProductCatalog catalog, OrderManager orders,
            CapacityManagers capacityManagers, OrderStock orderStock) {
        this.orderStock = orderStock;
        this.inventory = inventory;
        this.catalog = catalog;
        this.orders = orders;
        this.capacityManagers = capacityManagers;
    }

    @GetMapping("/api/capacity-managers")
    List<CapacityManagerView> capacityManagers() {
        return capacityManagers.all().stream()
                .map(named -> new CapacityManagerView(named.name(), named.description()))
                .toList();
    }

    /**
     * Starts tracking {@code id} as a service.
     *
     * @throws RuleViolationException (409) if the product is already tracked, as goods or as a service
     * @throws IllegalArgumentException (400) if no capacity manager has the given name
     */
    @PutMapping("/api/products/{id}/service-inventory")
    @Transactional
    ResponseEntity<StockView> track(@PathVariable String id, @RequestBody NewServiceInventory request) {
        ProductType type = product(id);
        if (inventory.findInventoryEntry(type.id()).isPresent()) {
            throw new RuleViolationException("§8.6", id + " is already tracked");
        }
        CapacityManager manager = request.capacityManager() == null ? null
                : capacityManagers.find(request.capacityManager()).orElseThrow(() -> new IllegalArgumentException(
                        "§8.7 no capacity manager is named " + request.capacityManager()));
        ServiceType service = new ServiceType(type, new ValidityPeriod(request.operatesFrom(), request.operatesUntil()));
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(service, null,
                StockController.ruleSet(request.cancellation()), manager));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/products/{id}/stock").buildAndExpand(id).toUri();
        return ResponseEntity.created(location).body(StockView.of(inventory, orders, capacityManagers, type.id(), Instant.now()));
    }

    /**
     * Schedules slots of {@code id}, which serves its waiting list.
     *
     * @throws RuleViolationException (409) if the product is tracked as goods
     * @throws IllegalArgumentException (400) if the request is out of bounds or a slot falls outside the period of
     *     operation
     */
    @PostMapping("/api/products/{id}/slots")
    @Transactional
    List<SlotView> addSlots(@PathVariable String id, @RequestBody NewSlots request) {
        ServiceInventoryEntry entry = serviceEntry(id);
        int every = request.checkedEvery();
        Instant now = Instant.now();
        List<ServiceInstance> added = orderStock.addSlots(entry.serviceType(), request.start(),
                Duration.ofMinutes(request.minutes()), Duration.ofMinutes(every), request.count(), now);
        return views(entry.serviceType().id(), added, now);
    }

    /** The slots of {@code id} scheduled between {@code from} and {@code to} (default: the next 28 days). */
    @GetMapping("/api/products/{id}/slots")
    @Transactional
    List<SlotView> slots(@PathVariable String id, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        ServiceInventoryEntry entry = serviceEntry(id);
        Instant now = Instant.now();
        Instant start = from == null ? now : from;
        Instant end = to == null ? start.plus(WINDOW) : to;
        ProductIdentifier product = entry.serviceType().id();
        orderStock.serveWaitingList(product, now); // slots released since the last look go to whoever waits
        return views(product, inventory.serviceInstances(product, ValidityPeriod.between(start, end)), now);
    }

    /**
     * Takes a slot a step through its life (§7.26).
     *
     * @throws RuleViolationException (409) if Figure 7.25 doesn't allow the step
     */
    @PostMapping("/api/products/{id}/slots/{serial}/events")
    @Transactional
    SlotView slotEvent(@PathVariable String id, @PathVariable String serial, @RequestBody NewSlotEvent request) {
        ProductIdentifier product = serviceEntry(id).serviceType().id();
        ServiceInstance slot = inventory.findServiceInstance(new SerialNumber(serial))
                .filter(found -> found.serviceType().id().equals(product))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no slot " + serial));
        Instant now = Instant.now();
        ServiceInstance updated = request.applyTo(slot, now);
        inventory.updateServiceInstance(updated);
        if (updated.status() == ServiceDeliveryStatus.CANCELLED) {
            orderStock.slotCancelled(updated.serialNumber(), now);
        }
        orderStock.serveWaitingList(product, now); // a slot moved back within the horizon may serve the waiting list
        return views(product, List.of(updated), now).getFirst();
    }

    private List<SlotView> views(ProductIdentifier product, List<ServiceInstance> slots, Instant now) {
        Map<SerialNumber, OrderStock.Booking> bookings = orderStock.bookings(product);
        Set<SerialNumber> onSale = inventory.availableServiceInstances(product, ValidityPeriod.ALWAYS, now).stream()
                .map(ServiceInstance::serialNumber)
                .collect(Collectors.toSet());
        return slots.stream()
                .map(slot -> SlotView.of(slot, bookings.get(slot.serialNumber()), onSale.contains(slot.serialNumber())))
                .toList();
    }

    /** The service entry of {@code id}: 404 if it is unknown or untracked, 409 if it is tracked as goods. */
    private ServiceInventoryEntry serviceEntry(String id) {
        ProductType type = product(id);
        if (inventory.findInventoryEntry(type.id()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, id + " isn't tracked");
        }
        return inventory.findServiceInventoryEntry(type.id()).orElseThrow(() -> new RuleViolationException("§8.6",
                id + " is tracked as goods: add stock instead"));
    }

    private ProductType product(String id) {
        return catalog.findProductTypeByProductIdentifier(new ProductIdentifier(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no product " + id));
    }
}
