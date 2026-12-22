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

    @Override
    public void addInventoryEntry(InventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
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
        if (!entries.containsKey(product)) {
            addInventoryEntry(new InventoryEntry(instance.type()));
        }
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
        return available(product).size();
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
            List<SerialNumber> free = available(product);
            if (free.size() < request.numberRequested()) {
                return;
            }
            waiting.remove(request);
            // Calls may arrive out of time order; a reservation is never actioned before its request was received.
            Instant actioned = at.isBefore(request.dateReceived()) ? request.dateReceived() : at;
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

    private List<SerialNumber> available(ProductIdentifier product) {
        return held(product).stream().map(Stocked::serial).filter(serial -> !reservedBy.containsKey(serial)).toList();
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
    }

    private record Stocked(ProductInstance instance, Instant arrived) {

        SerialNumber serial() {
            return instance.serialNumber();
        }
    }
}
