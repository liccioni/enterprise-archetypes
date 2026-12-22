package dev.archetypes.inventory;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** An {@link Inventory} held in memory. Not thread-safe. */
public final class InMemoryInventory implements Inventory {

    private static final RuleContext NO_FACTS = RuleContext.named("no facts");

    private final Map<ProductIdentifier, InventoryEntry> entries = new LinkedHashMap<>();
    /** Each entry's stock, oldest arrival first. */
    private final Map<ProductIdentifier, List<Stocked>> stock = new HashMap<>();
    private final Map<SerialNumber, ProductIdentifier> productOf = new HashMap<>();
    /** Current reservations, in the order they were made. */
    private final Map<ReservationIdentifier, Reservation> reservations = new LinkedHashMap<>();
    private final Map<SerialNumber, ReservationIdentifier> reservedBy = new HashMap<>();
    /** Waiting requests, earliest received first. */
    private final List<ReservationRequest> waiting = new ArrayList<>();
    /** Every request identifier ever used, so one is never reused after its reservation ends. */
    private final Set<ReservationIdentifier> usedIdentifiers = new HashSet<>();
    /** Each entry's linked purchase orders, first linked first. */
    private final Map<ProductIdentifier, Set<OrderIdentifier>> purchaseOrders = new HashMap<>();
    /** The entries that are for services, each also kept as its plain entry in {@code entries}. */
    private final Map<ProductIdentifier, ServiceInventoryEntry> serviceEntries = new HashMap<>();
    /** The current version of every delivery in stock, under the serial number of its product instance. */
    private final Map<SerialNumber, ServiceInstance> services = new HashMap<>();

    @Override
    public void addInventoryEntry(InventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
        if (serviceEntries.containsKey(entry.type().id())) {
            throw new IllegalArgumentException("§8.6 " + entry.type().id().identifier()
                    + " has a service entry; replace it with addServiceInventoryEntry");
        }
        putEntry(entry);
    }

    private void putEntry(InventoryEntry entry) {
        entries.put(entry.type().id(), entry);
        stock.putIfAbsent(entry.type().id(), new ArrayList<>());
    }

    @Override
    public void removeInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        if (!entries.containsKey(product)) {
            throw new NoSuchElementException("the inventory has no entry for " + product.identifier());
        }
        if (!stock.get(product).isEmpty()) {
            throw new RuleViolationException("§8.4", "the entry for " + product.identifier() + " still holds stock");
        }
        if (waiting.stream().anyMatch(request -> request.product().equals(product))) {
            throw new RuleViolationException("§8.4", "the entry for " + product.identifier() + " has requests waiting");
        }
        entries.remove(product);
        serviceEntries.remove(product);
        stock.remove(product);
        purchaseOrders.remove(product);
    }

    @Override
    public Optional<InventoryEntry> findInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return Optional.ofNullable(entries.get(product));
    }

    @Override
    public List<ProductType> productTypes() {
        return entries.values().stream().map(InventoryEntry::type).toList();
    }

    @Override
    public void addProductInstance(ProductInstance instance, Instant at) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(at, "at");
        SerialNumber serial = instance.serialNumber();
        if (serial == null) {
            throw new IllegalArgumentException("§8.9 an instance in stock needs a serial number");
        }
        if (productOf.containsKey(serial)) {
            throw new IllegalArgumentException("§8.9 an instance numbered " + serial.identifier() + " is already in stock");
        }
        ProductIdentifier product = instance.type().id();
        if (serviceEntries.containsKey(product)) {
            throw new IllegalArgumentException("§8.6 " + product.identifier()
                    + " is a service; add its deliveries with addServiceInstance");
        }
        if (!entries.containsKey(product)) {
            putEntry(new InventoryEntry(instance.type()));
        }
        stock(instance, at);
    }

    /** Puts an instance whose serial number and entry have been checked in stock, then serves the waiting list. */
    private void stock(ProductInstance instance, Instant at) {
        ProductIdentifier product = instance.type().id();
        SerialNumber serial = instance.serialNumber();
        List<Stocked> held = stock.get(product);
        int position = held.size();
        while (position > 0 && held.get(position - 1).arrived().isAfter(at)) {
            position--;
        }
        held.add(position, new Stocked(instance, at));
        productOf.put(serial, product);
        serveWaitingList(product, at);
    }

    @Override
    public void removeProductInstance(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        ProductIdentifier product = requireInStock(serialNumber);
        ReservationIdentifier reservation = reservedBy.get(serialNumber);
        if (reservation != null) {
            throw new RuleViolationException("§8.9", "instance " + serialNumber.identifier()
                    + " is held by reservation " + reservation.identifier());
        }
        unstock(product, serialNumber);
    }

    @Override
    public List<ProductInstance> productInstances(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return held(product).stream().map(Stocked::instance).toList();
    }

    @Override
    public int numberAvailable(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return available(product, null).size();
    }

    @Override
    public int numberReserved(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return (int) held(product).stream().filter(stocked -> reservedBy.containsKey(stocked.serial())).count();
    }

    @Override
    public ReservationOutcome makeReservation(ReservationRequest request, Instant at) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(at, "at");
        if (usedIdentifiers.contains(request.id())) {
            throw new IllegalArgumentException("a reservation request " + request.id().identifier() + " already exists");
        }
        if (at.isBefore(request.dateReceived())) {
            throw new IllegalArgumentException("reservation request " + request.id().identifier()
                    + " can't be actioned before it was received");
        }
        InventoryEntry entry = entries.get(request.product());
        if (entry == null) {
            throw new NoSuchElementException("the inventory has no entry for " + request.product().identifier());
        }
        if (!holds(entry.availabilityPolicy(), request.context())) {
            throw new RuleViolationException("§8.8", "reservation request " + request.id().identifier()
                    + " fails the availability policy " + entry.availabilityPolicy().name());
        }
        int position = waiting.size();
        while (position > 0 && waiting.get(position - 1).dateReceived().isAfter(request.dateReceived())) {
            position--;
        }
        waiting.add(position, request);
        usedIdentifiers.add(request.id());
        serveWaitingList(request.product(), at);
        Reservation reservation = reservations.get(request.id());
        return reservation != null
                ? new ReservationOutcome.Reserved(reservation)
                : new ReservationOutcome.WaitListed(request);
    }

    @Override
    public boolean cancelReservation(ReservationIdentifier id, RuleContext cancellationContext, Instant at) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(at, "at");
        Optional<ReservationRequest> waitingRequest = waiting.stream().filter(r -> r.id().equals(id)).findFirst();
        if (waitingRequest.isPresent()) {
            // Nothing is held yet, so no policy applies; withdrawing the head may let the requests behind it through.
            waiting.remove(waitingRequest.get());
            serveWaitingList(waitingRequest.get().product(), at);
            return true;
        }
        Reservation reservation = requireReservation(id);
        if (at.isBefore(reservation.dateActioned())) {
            throw new IllegalArgumentException("reservation " + id.identifier()
                    + " can't be cancelled before it was actioned");
        }
        if (!holds(reservation.cancellationPolicy(), cancellationContext)) {
            return false;
        }
        release(reservation);
        serveWaitingList(reservation.request().product(), at);
        return true;
    }

    @Override
    public void fulfilReservation(ReservationIdentifier id) {
        Reservation reservation = requireReservation(id);
        release(reservation);
        reservation.instances().forEach(serial -> unstock(reservation.request().product(), serial));
    }

    @Override
    public Optional<Reservation> findReservation(ReservationIdentifier id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(reservations.get(id));
    }

    @Override
    public List<Reservation> findReservations(ValidityPeriod received, String requesterName) {
        Objects.requireNonNull(received, "received");
        return reservations.values().stream()
                .filter(reservation -> received.contains(reservation.request().dateReceived()))
                .filter(reservation -> requesterName == null
                        || reservation.request().requester().name().equalsIgnoreCase(requesterName))
                .toList();
    }

    @Override
    public List<ReservationRequest> waitingList() {
        return List.copyOf(waiting);
    }

    @Override
    public ReservationStatus reservationStatus(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        requireInStock(serialNumber);
        return reservedBy.containsKey(serialNumber) ? ReservationStatus.RESERVED : ReservationStatus.AVAILABLE;
    }

    @Override
    public void addPurchaseOrder(Order purchaseOrder) {
        Objects.requireNonNull(purchaseOrder, "purchaseOrder");
        if (purchaseOrder.kind() != OrderKind.PURCHASE) {
            throw new IllegalArgumentException("§8.5 only a purchase order brings stock, not sales order "
                    + purchaseOrder.id().identifier());
        }
        List<ProductIdentifier> stocked = purchaseOrder.lines().stream()
                .map(OrderLine::productType)
                .distinct()
                .filter(entries::containsKey)
                .toList();
        if (stocked.isEmpty()) {
            throw new NoSuchElementException("the inventory has no entry for any product type on purchase order "
                    + purchaseOrder.id().identifier());
        }
        stocked.forEach(product ->
                purchaseOrders.computeIfAbsent(product, p -> new LinkedHashSet<>()).add(purchaseOrder.id()));
    }

    @Override
    public List<OrderIdentifier> purchaseOrders(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return List.copyOf(purchaseOrders.getOrDefault(product, Set.of()));
    }

    @Override
    public List<Order> outstandingPurchaseOrders(ProductIdentifier product, OrderManager orders) {
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(orders, "orders");
        return purchaseOrders.getOrDefault(product, Set.of()).stream()
                .flatMap(id -> orders.findOrder(id).stream())
                .filter(order -> order.status() == OrderStatus.OPEN)
                .filter(order -> outstandingLines(order, product).findAny().isPresent())
                .toList();
    }

    @Override
    public int quantityOnOrder(ProductIdentifier product, OrderManager orders) {
        return quantityExpected(product, null, orders);
    }

    @Override
    public int quantityExpectedBy(ProductIdentifier product, Instant date, OrderManager orders) {
        return quantityExpected(product, Objects.requireNonNull(date, "date"), orders);
    }

    @Override
    public boolean needsRestock(ProductIdentifier product, RuleContext context, OrderManager orders) {
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(orders, "orders");
        InventoryEntry entry = entries.get(product);
        if (entry == null) {
            throw new NoSuchElementException("the inventory has no entry for " + product.identifier());
        }
        RestockPolicy policy = entry.restockPolicy();
        if (policy == null) {
            return false;
        }
        RuleContext supplied = RuleContext.named("inventory of " + product.identifier())
                .withVariable(RestockPolicy.NUMBER_AVAILABLE, BigDecimal.valueOf(numberAvailable(product)))
                .withVariable(RestockPolicy.NUMBER_RESERVED, BigDecimal.valueOf(numberReserved(product)))
                .withVariable(RestockPolicy.QUANTITY_ON_ORDER, BigDecimal.valueOf(quantityOnOrder(product, orders)));
        RuleContext facts = policy.restockContext().append(context == null ? NO_FACTS : context).append(supplied);
        return policy.restockRules().evaluate(facts).value();
    }

    @Override
    public void addServiceInventoryEntry(ServiceInventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
        ProductIdentifier product = entry.serviceType().id();
        if (entries.containsKey(product) && !serviceEntries.containsKey(product)) {
            throw new IllegalArgumentException("§8.6 " + product.identifier() + " has an entry for goods");
        }
        serviceEntries.put(product, entry);
        putEntry(entry.entry());
    }

    @Override
    public Optional<ServiceInventoryEntry> findServiceInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return Optional.ofNullable(serviceEntries.get(product));
    }

    @Override
    public void addServiceInstance(ServiceInstance serviceInstance, Instant at) {
        Objects.requireNonNull(serviceInstance, "serviceInstance");
        Objects.requireNonNull(at, "at");
        SerialNumber serial = serviceInstance.serialNumber();
        ProductIdentifier product = serviceInstance.serviceType().id();
        if (serviceInstance.status() != ServiceDeliveryStatus.SCHEDULED) {
            throw new IllegalArgumentException("§8.6 only a scheduled delivery goes into stock, not "
                    + serial.identifier() + ", which is " + serviceInstance.status());
        }
        if (productOf.containsKey(serial)) {
            throw new IllegalArgumentException("§8.9 an instance numbered " + serial.identifier() + " is already in stock");
        }
        if (entries.containsKey(product) && !serviceEntries.containsKey(product)) {
            throw new IllegalArgumentException("§8.6 " + product.identifier() + " has an entry for goods");
        }
        if (!serviceEntries.containsKey(product)) {
            addServiceInventoryEntry(new ServiceInventoryEntry(serviceInstance.serviceType()));
        }
        services.put(serial, serviceInstance);
        stock(serviceInstance.instance(), at);
    }

    @Override
    public void updateServiceInstance(ServiceInstance serviceInstance) {
        Objects.requireNonNull(serviceInstance, "serviceInstance");
        SerialNumber serial = serviceInstance.serialNumber();
        ServiceInstance stored = services.get(serial);
        if (stored == null) {
            throw new NoSuchElementException("no delivery numbered " + serial.identifier() + " is in stock");
        }
        if (!stored.serviceType().equals(serviceInstance.serviceType())) {
            throw new IllegalArgumentException("delivery " + serial.identifier() + " is of "
                    + stored.serviceType().id().identifier() + ", not "
                    + serviceInstance.serviceType().id().identifier());
        }
        if (!sameInstance(stored.instance(), serviceInstance.instance())) {
            throw new IllegalArgumentException("§8.6 an update of delivery " + serial.identifier()
                    + " can't change its product instance");
        }
        if (!reachable(stored.status(), serviceInstance.status())) {
            throw new RuleViolationException("§7.26", "delivery " + serial.identifier() + " can't go from "
                    + stored.status() + " to " + serviceInstance.status());
        }
        if (serviceInstance.status() != ServiceDeliveryStatus.SCHEDULED
                && (!Objects.equals(stored.scheduledStart(), serviceInstance.scheduledStart())
                        || !Objects.equals(stored.scheduledEnd(), serviceInstance.scheduledEnd()))) {
            throw new RuleViolationException("§7.26", "delivery " + serial.identifier()
                    + " can be rescheduled only while it is SCHEDULED");
        }
        services.put(serial, serviceInstance);
    }

    /** Whether two versions of an instance agree in every field; {@code ProductInstance} equality is by serial number. */
    private static boolean sameInstance(ProductInstance stored, ProductInstance copy) {
        return stored.type().equals(copy.type())
                && Set.copyOf(stored.features()).equals(Set.copyOf(copy.features()))
                && Objects.equals(stored.salePrice(), copy.salePrice())
                && Objects.equals(stored.batch(), copy.batch());
    }

    /** Whether Figure 7.25 can lead from {@code from} to {@code to}, staying put included, in one or more steps. */
    private static boolean reachable(ServiceDeliveryStatus from, ServiceDeliveryStatus to) {
        return switch (from) {
            case SCHEDULED -> true;
            case EXECUTING -> to != ServiceDeliveryStatus.SCHEDULED;
            case CANCELLED, COMPLETED -> false;
        };
    }

    @Override
    public Optional<ServiceInstance> findServiceInstance(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        return Optional.ofNullable(services.get(serialNumber));
    }

    @Override
    public List<ServiceInstance> serviceInstances(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        if (!serviceEntries.containsKey(product)) {
            return List.of();
        }
        return held(product).stream().map(stocked -> services.get(stocked.serial())).toList();
    }

    @Override
    public List<ServiceInstance> serviceInstances(ProductIdentifier product, ValidityPeriod period) {
        Objects.requireNonNull(period, "period");
        return serviceInstances(product).stream().filter(delivery -> during(delivery, period)).toList();
    }

    @Override
    public List<ServiceInstance> availableServiceInstances(
            ProductIdentifier product, ValidityPeriod period, Instant at) {
        Objects.requireNonNull(at, "at");
        return serviceInstances(product, period).stream()
                .filter(delivery -> !reservedBy.containsKey(delivery.serialNumber()))
                .filter(delivery -> onSale(delivery, at))
                .toList();
    }

    /**
     * Whether a delivery's time overlaps {@code period}: its scheduled times if it has any, otherwise its actual
     * times, ongoing if it is still executing; a delivery with neither has no time.
     */
    private static boolean during(ServiceInstance delivery, ValidityPeriod period) {
        if (delivery.scheduledStart() != null || delivery.scheduledEnd() != null) {
            return spans(delivery.scheduledStart(), delivery.scheduledEnd(), period);
        }
        if (delivery.start() == null) {
            return false;
        }
        return delivery.end() == null
                ? ValidityPeriod.from(delivery.start()).overlaps(period)
                : spans(delivery.start(), delivery.end(), period);
    }

    /** Whether {@code from}–{@code to} overlaps {@code period}; one time, or two equal ones, is an instant. */
    private static boolean spans(Instant from, Instant to, ValidityPeriod period) {
        if (from == null) {
            return period.contains(to);
        }
        if (to == null || !to.isAfter(from)) {
            return period.contains(from);
        }
        return ValidityPeriod.between(from, to).overlaps(period);
    }

    /** Items still to come on outstanding lines for {@code product} expected by {@code date}; any date if null. */
    private int quantityExpected(ProductIdentifier product, Instant date, OrderManager orders) {
        return outstandingPurchaseOrders(product, orders).stream()
                .mapToInt(order -> outstandingLines(order, product)
                        .filter(line -> date == null
                                || line.expectedDeliveryDate() != null && !line.expectedDeliveryDate().isAfter(date))
                        .mapToInt(line -> order.numberOutstanding(line.id()))
                        .sum())
                .sum();
    }

    private static Stream<OrderLine> outstandingLines(Order order, ProductIdentifier product) {
        return order.lines().stream()
                .filter(line -> line.productType().equals(product))
                .filter(line -> order.numberOutstanding(line.id()) > 0);
    }

    /** Meets waiting requests for {@code product} in order, stopping at the first that can't be met in full. */
    private void serveWaitingList(ProductIdentifier product, Instant at) {
        while (true) {
            Optional<ReservationRequest> next =
                    waiting.stream().filter(request -> request.product().equals(product)).findFirst();
            if (next.isEmpty()) {
                return;
            }
            ReservationRequest request = next.get();
            // Calls may arrive out of time order; a reservation is never actioned before its request was received,
            // and the capacity manager is asked about the time it is actioned.
            Instant actioned = at.isBefore(request.dateReceived()) ? request.dateReceived() : at;
            List<SerialNumber> free = available(product, actioned);
            if (free.size() < request.numberRequested()) {
                return;
            }
            waiting.remove(request);
            RuleSet policy = entries.get(product).cancellationPolicy();
            Reservation reservation = new Reservation(
                    request, actioned, free.subList(0, request.numberRequested()), policy);
            reservations.put(request.id(), reservation);
            reservation.instances().forEach(serial -> reservedBy.put(serial, request.id()));
        }
    }

    private static boolean holds(RuleSet policy, RuleContext context) {
        return policy == null || policy.evaluate(context == null ? NO_FACTS : context).value();
    }

    /**
     * The unreserved instances of {@code product} that can be reserved: for a service, SCHEDULED deliveries the
     * capacity manager releases at {@code at}, or all SCHEDULED ones if {@code at} is null.
     */
    private List<SerialNumber> available(ProductIdentifier product, Instant at) {
        return held(product).stream()
                .map(Stocked::serial)
                .filter(serial -> !reservedBy.containsKey(serial))
                .filter(serial -> !services.containsKey(serial) || onSale(services.get(serial), at))
                .toList();
    }

    /** Whether an unreserved delivery can be sold at {@code at}; if {@code at} is null, whether it is scheduled. */
    private boolean onSale(ServiceInstance delivery, Instant at) {
        if (delivery.status() != ServiceDeliveryStatus.SCHEDULED) {
            return false;
        }
        CapacityManager manager = serviceEntries.get(delivery.serviceType().id()).capacityManager();
        return at == null || manager == null || manager.releaseServiceInstance(delivery, at);
    }

    private void release(Reservation reservation) {
        reservations.remove(reservation.id());
        reservation.instances().forEach(reservedBy::remove);
    }

    private List<Stocked> held(ProductIdentifier product) {
        return stock.getOrDefault(product, List.of());
    }

    private Reservation requireReservation(ReservationIdentifier id) {
        Objects.requireNonNull(id, "id");
        Reservation reservation = reservations.get(id);
        if (reservation == null) {
            throw new NoSuchElementException("no current reservation " + id.identifier());
        }
        return reservation;
    }

    private ProductIdentifier requireInStock(SerialNumber serialNumber) {
        ProductIdentifier product = productOf.get(serialNumber);
        if (product == null) {
            throw new NoSuchElementException("no instance numbered " + serialNumber.identifier() + " is in stock");
        }
        return product;
    }

    private void unstock(ProductIdentifier product, SerialNumber serialNumber) {
        stock.get(product).removeIf(stocked -> stocked.serial().equals(serialNumber));
        productOf.remove(serialNumber);
        services.remove(serialNumber);
    }

    private record Stocked(ProductInstance instance, Instant arrived) {

        SerialNumber serial() {
            return instance.serialNumber();
        }
    }
}
