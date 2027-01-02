package dev.archetypes.example.spring.inventory;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.inventory.ReservationRequestEntity.Status;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.support.LibraryJson;
import dev.archetypes.example.spring.product.ProductJson;
import dev.archetypes.example.persistence.rule.RuleContextJson;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.inventory.CapacityManager;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.Reservation;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationOutcome;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.inventory.ReservationStatus;
import dev.archetypes.inventory.RestockPolicy;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * An {@link Inventory} of goods and services backed by JPA. It behaves as {@code InMemoryInventory} does, as
 * {@code JpaInventoryTest}, {@code JpaInventoryPurchaseOrdersTest} and {@code JpaServiceInventoryTest} check by
 * rerunning the in-memory inventory's test cases against it: the same exceptions for the same misuse, stock oldest
 * arrival first, the waiting list served first come, first served and in full or not at all, reservations listed in
 * the order made, and a request identifier never reused.
 *
 * <p>Services are stored beside goods (§8.6–8.7): a service entry is an entry row that also holds its
 * {@link ServiceType}, and a delivery in stock is a stock row that also holds the rest of its {@link ServiceInstance}
 * (its service type, status and times). An entry is for goods or for services, never both, as in memory. A
 * {@link CapacityManager} is behaviour, not data, so an entry keeps the bean name of one of the app's
 * {@link CapacityManagers}: an entry whose capacity manager isn't one of those beans is refused with
 * {@link IllegalArgumentException}, and reading an entry whose capacity manager's name is no longer registered throws
 * {@link IllegalStateException}.
 *
 * <p>Known gaps against the in-memory inventory, which accepts all of these:
 * <ul>
 *   <li>a product type or instance priced in a currency the app's {@link CurrencyRegistry} doesn't know is refused
 *       with {@link NoSuchElementException}, since its row couldn't be read back;
 *   <li>an instance whose sale price is an {@code ArbitraryPrice}, or whose batch, is signed with a
 *       {@link dev.archetypes.party.PartyAuthentication} other than the app's own {@code AppAuthentication} is
 *       refused with {@link IllegalArgumentException}, as {@link LibraryJson#signature} refuses it;
 *   <li>the {@code seq} counters are read and incremented without locking, so like it this assumes one writer (the
 *       instances a reservation claims are locked, so claims are safe);
 *   <li>{@code findReservations} loads every current reservation and filters in Java, and so do the service
 *       queries and {@code numberAvailable} for a service with the entry's deliveries;
 *   <li>an update of a delivery keeps the product instance it was stocked with, so a copy whose product type differs
 *       in anything but its identifier (which the in-memory inventory accepts and keeps) reads back with the original.
 * </ul>
 */
@Component
@Transactional
public class JpaInventory implements Inventory {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(JpaInventory.class);
    private static final RuleContext NO_FACTS = RuleContext.named("no facts");

    private final InventoryEntryRepository entries;
    private final StockRepository stock;
    private final ReservationRequestRepository requests;
    private final UsedReservationIdentifierRepository usedIdentifiers;
    private final CurrencyRegistry currencies;
    private final CapacityManagers capacityManagers;

    JpaInventory(InventoryEntryRepository entries, StockRepository stock, ReservationRequestRepository requests,
            UsedReservationIdentifierRepository usedIdentifiers, CurrencyRegistry currencies,
            CapacityManagers capacityManagers) {
        this.entries = entries;
        this.stock = stock;
        this.requests = requests;
        this.usedIdentifiers = usedIdentifiers;
        this.currencies = currencies;
        this.capacityManagers = capacityManagers;
    }

    @Override
    public void addInventoryEntry(InventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
        Optional<InventoryEntryEntity> stored = entries.findById(entry.type().id().identifier());
        if (stored.isPresent() && isService(stored.get())) {
            throw new IllegalArgumentException("§8.6 " + entry.type().id().identifier()
                    + " has a service entry; replace it with addServiceInventoryEntry");
        }
        entries.save(putEntry(stored, entry));
    }

    /** Writes {@code entry} over the stored row, or onto a new one after the last, and returns the row to save. */
    private InventoryEntryEntity putEntry(Optional<InventoryEntryEntity> stored, InventoryEntry entry) {
        InventoryEntryEntity entity = stored.orElseGet(() -> {
            InventoryEntryEntity added = new InventoryEntryEntity(entry.type().id().identifier());
            added.seq = entries.lastSeq() + 1;
            return added;
        });
        entity.productType = Json.write(ProductJson.productType(entry.type(), currencies));
        entity.availabilityPolicy = toJson(entry.availabilityPolicy());
        entity.cancellationPolicy = toJson(entry.cancellationPolicy());
        RestockPolicy restock = entry.restockPolicy();
        entity.restockRules = restock == null ? null : RuleSetJson.toJson(restock.restockRules());
        entity.restockContext = restock == null ? null : RuleContextJson.toJson(restock.restockContext());
        return entity;
    }

    @Override
    public void removeInventoryEntry(ProductIdentifier product) {
        InventoryEntryEntity entity = requireEntry(product);
        if (stock.existsByProductId(entity.productId)) {
            throw new RuleViolationException("§8.4", "the entry for " + product.identifier() + " still holds stock");
        }
        if (requests.existsByStatusAndProductId(Status.WAITING, entity.productId)) {
            throw new RuleViolationException("§8.4", "the entry for " + product.identifier() + " has requests waiting");
        }
        entries.delete(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InventoryEntry> findInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return entries.findById(product.identifier()).map(this::toEntry);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> productTypes() {
        return entries.findAllByOrderBySeq().stream().map(this::typeOf).toList();
    }

    @Override
    public void addProductInstance(ProductInstance instance, Instant at) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(at, "at");
        SerialNumber serial = instance.serialNumber();
        if (serial == null) {
            throw new IllegalArgumentException("§8.9 an instance in stock needs a serial number");
        }
        if (stock.existsById(serial.identifier())) {
            throw new IllegalArgumentException(
                    "§8.9 an instance numbered " + serial.identifier() + " is already in stock");
        }
        Optional<InventoryEntryEntity> entry = entries.findById(instance.type().id().identifier());
        if (entry.isPresent() && isService(entry.get())) {
            throw new IllegalArgumentException("§8.6 " + instance.type().id().identifier()
                    + " is a service; add its deliveries with addServiceInstance");
        }
        if (entry.isEmpty()) {
            entries.save(putEntry(entry, new InventoryEntry(instance.type())));
        }
        stock(instance, null, at);
    }

    /** Puts an instance whose serial number and entry have been checked in stock, then serves the waiting list. */
    private void stock(ProductInstance instance, ServiceInstance delivery, Instant at) {
        StockedInstanceEntity stocked = new StockedInstanceEntity(instance.serialNumber().identifier(),
                instance.type().id().identifier(), stock.lastSeq() + 1, at,
                Json.write(ProductJson.productInstance(instance, currencies)));
        stocked.serviceInstance =
                delivery == null ? null : Json.write(ProductJson.serviceInstance(delivery, currencies));
        stock.save(stocked);
        serveWaitingList(instance.type().id().identifier(), at);
    }

    @Override
    public void removeProductInstance(SerialNumber serialNumber) {
        StockedInstanceEntity stocked = requireInStock(serialNumber);
        if (stocked.reservedBy != null) {
            throw new RuleViolationException("§8.9", "instance " + serialNumber.identifier()
                    + " is held by reservation " + stocked.reservedBy);
        }
        stock.delete(stocked);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductInstance> productInstances(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return stock.findByProductIdOrderByArrivedAscSeqAsc(product.identifier()).stream()
                .map(stocked -> ProductJson.productInstance(Json.read(stocked.instance), currencies))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int numberAvailable(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        Optional<InventoryEntryEntity> entry = entries.findById(product.identifier());
        if (entry.isPresent() && isService(entry.get())) {
            return available(entry.get(), null, false).size();
        }
        return stock.countByProductIdAndReservedByIsNull(product.identifier());
    }

    @Override
    @Transactional(readOnly = true)
    public int numberReserved(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return stock.countByProductIdAndReservedByIsNotNull(product.identifier());
    }

    @Override
    public ReservationOutcome makeReservation(ReservationRequest request, Instant at) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(at, "at");
        if (usedIdentifiers.existsById(request.id().identifier())) {
            throw new IllegalArgumentException(
                    "a reservation request " + request.id().identifier() + " already exists");
        }
        if (at.isBefore(request.dateReceived())) {
            throw new IllegalArgumentException("reservation request " + request.id().identifier()
                    + " can't be actioned before it was received");
        }
        InventoryEntryEntity entry = requireEntry(request.product());
        RuleSet availability = fromJson(entry.availabilityPolicy);
        if (!holds(availability, request.context())) {
            throw new RuleViolationException("§8.8", "reservation request " + request.id().identifier()
                    + " fails the availability policy " + availability.name());
        }
        requests.save(toEntity(request));
        usedIdentifiers.save(new UsedReservationIdentifierEntity(request.id().identifier()));
        serveWaitingList(entry.productId, at);
        return currentReservation(request.id())
                .<ReservationOutcome>map(ReservationOutcome.Reserved::new)
                .orElseGet(() -> new ReservationOutcome.WaitListed(request));
    }

    @Override
    public boolean cancelReservation(ReservationIdentifier id, RuleContext cancellationContext, Instant at) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(at, "at");
        Optional<ReservationRequestEntity> stored = requests.findById(id.identifier());
        if (stored.isPresent() && stored.get().status == Status.WAITING) {
            // Nothing is held yet, so no policy applies; withdrawing the head may let the requests behind it through.
            requests.delete(stored.get());
            serveWaitingList(stored.get().productId, at);
            return true;
        }
        ReservationRequestEntity reservation = stored.orElseThrow(() -> noReservation(id));
        if (at.isBefore(reservation.dateActioned)) {
            throw new IllegalArgumentException("reservation " + id.identifier()
                    + " can't be cancelled before it was actioned");
        }
        if (!holds(fromJson(reservation.cancellationPolicy), cancellationContext)) {
            return false;
        }
        stock.findByReservedByOrderByArrivedAscSeqAsc(reservation.id).forEach(stocked -> stocked.reservedBy = null);
        requests.delete(reservation);
        serveWaitingList(reservation.productId, at);
        return true;
    }

    @Override
    public void fulfilReservation(ReservationIdentifier id) {
        ReservationRequestEntity reservation = requireReservation(id);
        stock.deleteAll(stock.findByReservedByOrderByArrivedAscSeqAsc(reservation.id));
        requests.delete(reservation);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Reservation> findReservation(ReservationIdentifier id) {
        Objects.requireNonNull(id, "id");
        return currentReservation(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> findReservations(ValidityPeriod received, String requesterName) {
        Objects.requireNonNull(received, "received");
        return requests.findByStatusOrderByReservedSeq(Status.RESERVED).stream()
                .map(this::toReservation)
                .filter(reservation -> received.contains(reservation.request().dateReceived()))
                .filter(reservation -> requesterName == null
                        || reservation.request().requester().name().equalsIgnoreCase(requesterName))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservationRequest> waitingList() {
        return requests.findByStatusOrderByDateReceivedAscSeqAsc(Status.WAITING).stream()
                .map(JpaInventory::toRequest)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReservationStatus reservationStatus(SerialNumber serialNumber) {
        return requireInStock(serialNumber).reservedBy == null
                ? ReservationStatus.AVAILABLE
                : ReservationStatus.RESERVED;
    }

    // ---- purchase orders and restocking (§8.5) ----

    @Override
    public void addPurchaseOrder(Order purchaseOrder) {
        Objects.requireNonNull(purchaseOrder, "purchaseOrder");
        if (purchaseOrder.kind() != OrderKind.PURCHASE) {
            throw new IllegalArgumentException("§8.5 only a purchase order brings stock, not sales order "
                    + purchaseOrder.id().identifier());
        }
        List<InventoryEntryEntity> stocked = purchaseOrder.lines().stream()
                .map(OrderLine::productType)
                .distinct()
                .flatMap(product -> entries.findById(product.identifier()).stream())
                .toList();
        if (stocked.isEmpty()) {
            throw new NoSuchElementException("the inventory has no entry for any product type on purchase order "
                    + purchaseOrder.id().identifier());
        }
        String orderId = purchaseOrder.id().identifier();
        stocked.stream()
                .filter(entry -> !entry.purchaseOrders.contains(orderId))
                .forEach(entry -> entry.purchaseOrders.add(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderIdentifier> purchaseOrders(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return entries.findById(product.identifier())
                .map(entry -> entry.purchaseOrders.stream().map(OrderIdentifier::new).toList())
                .orElse(List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> outstandingPurchaseOrders(ProductIdentifier product, OrderManager orders) {
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(orders, "orders");
        return purchaseOrders(product).stream()
                .flatMap(id -> orders.findOrder(id).stream())
                .filter(order -> order.status() == OrderStatus.OPEN)
                .filter(order -> outstandingLines(order, product).findAny().isPresent())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int quantityOnOrder(ProductIdentifier product, OrderManager orders) {
        return quantityExpected(product, null, orders);
    }

    @Override
    @Transactional(readOnly = true)
    public int quantityExpectedBy(ProductIdentifier product, Instant date, OrderManager orders) {
        return quantityExpected(product, Objects.requireNonNull(date, "date"), orders);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean needsRestock(ProductIdentifier product, RuleContext context, OrderManager orders) {
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(orders, "orders");
        RestockPolicy policy = toEntry(requireEntry(product)).restockPolicy();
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

    // ---- services (§8.6–8.7) ----

    @Override
    public void addServiceInventoryEntry(ServiceInventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
        ProductIdentifier product = entry.serviceType().id();
        Optional<InventoryEntryEntity> stored = entries.findById(product.identifier());
        if (stored.isPresent() && !isService(stored.get())) {
            throw new IllegalArgumentException("§8.6 " + product.identifier() + " has an entry for goods");
        }
        String capacityManager = capacityManagers.nameOf(entry.capacityManager());
        InventoryEntryEntity entity = putEntry(stored, entry.entry());
        entity.serviceType = Json.write(ProductJson.serviceType(entry.serviceType(), currencies));
        entity.capacityManager = capacityManager;
        entries.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceInventoryEntry> findServiceInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return entries.findById(product.identifier()).filter(JpaInventory::isService).map(this::toServiceEntry);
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
        if (stock.existsById(serial.identifier())) {
            throw new IllegalArgumentException(
                    "§8.9 an instance numbered " + serial.identifier() + " is already in stock");
        }
        Optional<InventoryEntryEntity> entry = entries.findById(product.identifier());
        if (entry.isPresent() && !isService(entry.get())) {
            throw new IllegalArgumentException("§8.6 " + product.identifier() + " has an entry for goods");
        }
        if (entry.isEmpty()) {
            addServiceInventoryEntry(new ServiceInventoryEntry(serviceInstance.serviceType()));
        }
        stock(serviceInstance.instance(), serviceInstance, at);
    }

    @Override
    public void updateServiceInstance(ServiceInstance serviceInstance) {
        Objects.requireNonNull(serviceInstance, "serviceInstance");
        SerialNumber serial = serviceInstance.serialNumber();
        StockedInstanceEntity stocked = stock.findById(serial.identifier())
                .filter(row -> row.serviceInstance != null)
                .orElseThrow(() -> new NoSuchElementException(
                        "no delivery numbered " + serial.identifier() + " is in stock"));
        ServiceInstance stored = toServiceInstance(stocked);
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
        stocked.serviceInstance = Json.write(ProductJson.serviceInstance(serviceInstance, currencies));
    }

    /**
     * Whether two versions of an instance agree in every field; {@code ProductInstance} equality is by serial. Their
     * types already agree: each is its delivery's service type's, and the service types have been compared.
     */
    private static boolean sameInstance(ProductInstance stored, ProductInstance copy) {
        return Set.copyOf(stored.features()).equals(Set.copyOf(copy.features()))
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
    @Transactional(readOnly = true)
    public Optional<ServiceInstance> findServiceInstance(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        return stock.findById(serialNumber.identifier())
                .filter(row -> row.serviceInstance != null)
                .map(this::toServiceInstance);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> serviceInstances(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return deliveries(product).stream().map(Delivery::delivery).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> serviceInstances(ProductIdentifier product, ValidityPeriod period) {
        Objects.requireNonNull(period, "period");
        return serviceInstances(product).stream().filter(delivery -> during(delivery, period)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> availableServiceInstances(
            ProductIdentifier product, ValidityPeriod period, Instant at) {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(period, "period");
        List<Delivery> deliveries = deliveries(product);
        if (deliveries.isEmpty()) {
            return List.of();
        }
        CapacityManager manager = capacityManagers.named(requireEntry(product).capacityManager);
        return deliveries.stream()
                .filter(delivery -> delivery.stocked().reservedBy == null)
                .map(Delivery::delivery)
                .filter(delivery -> during(delivery, period))
                .filter(delivery -> onSale(delivery, manager, at))
                .toList();
    }

    /** The deliveries in stock of {@code product}, in stock order; none if it has no service entry. */
    private List<Delivery> deliveries(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        if (entries.findById(product.identifier()).filter(JpaInventory::isService).isEmpty()) {
            return List.of();
        }
        return stock.findByProductIdOrderByArrivedAscSeqAsc(product.identifier()).stream()
                .map(stocked -> new Delivery(stocked, toServiceInstance(stocked)))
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

    /**
     * Whether an unreserved delivery can be sold at {@code at}: it is scheduled and {@code manager}, if any, releases
     * it then. If {@code at} is null, whether it is scheduled.
     */
    private static boolean onSale(ServiceInstance delivery, CapacityManager manager, Instant at) {
        if (delivery.status() != ServiceDeliveryStatus.SCHEDULED) {
            return false;
        }
        return at == null || manager == null || manager.releaseServiceInstance(delivery, at);
    }

    /** A delivery in stock: its row, for what holds it, and the delivery read from it. */
    private record Delivery(StockedInstanceEntity stocked, ServiceInstance delivery) {}

    // ---- the waiting list ----

    /**
     * Puts a reservation back on the waiting list at its first place, freeing what it holds, then serves the list
     * (bug #96): a booked slot that is cancelled can't be delivered, so the order needs another. No cancellation policy
     * applies, since the customer didn't cancel.
     */
    public void requeue(ReservationIdentifier id, Instant at) {
        ReservationRequestEntity reservation = requireReservation(id);
        stock.findByReservedByOrderByArrivedAscSeqAsc(reservation.id).forEach(stocked -> stocked.reservedBy = null);
        reservation.status = Status.WAITING;
        reservation.dateActioned = null;
        reservation.reservedSeq = null;
        reservation.cancellationPolicy = null;
        requests.saveAndFlush(reservation);
        serveWaitingList(reservation.productId, at);
    }

    /**
     * Serves the waiting list of {@code product} at {@code at} (#95): the library re-runs its capacity check only when
     * stock is added or freed, so slots a capacity manager releases as time passes are given out when someone next
     * looks at the product or an order waiting for it. A failure serving this product is logged, not thrown, so it
     * never fails the caller or other products' lists.
     *
     * @return the requests served, in the order they were waiting
     */
    public List<ReservationIdentifier> serveWaitingList(ProductIdentifier product, Instant at) {
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(at, "at");
        List<ReservationRequestEntity> waiting = requests.findByStatusOrderByDateReceivedAscSeqAsc(Status.WAITING)
                .stream().filter(request -> request.productId.equals(product.identifier())).toList();
        if (waiting.isEmpty()) {
            return List.of();
        }
        try {
            serveWaitingList(product.identifier(), at);
        } catch (RuntimeException broken) {
            // One product's broken capacity manager (or a bean no longer registered) must not fail the request that
            // happened to look at it, nor the other products: its list stays as it was (#138).
            LOG.warn("couldn't serve the waiting list of {}", product.identifier(), broken);
        }
        return waiting.stream().filter(request -> request.status == Status.RESERVED)
                .map(request -> new ReservationIdentifier(request.id)).toList();
    }

    /** Meets waiting requests for {@code productId} in order, stopping at the first that can't be met in full. */
    private void serveWaitingList(String productId, Instant at) {
        while (true) {
            Optional<ReservationRequestEntity> next =
                    requests.findFirstByStatusAndProductIdOrderByDateReceivedAscSeqAsc(Status.WAITING, productId);
            if (next.isEmpty()) {
                return;
            }
            ReservationRequestEntity request = next.get();
            InventoryEntryEntity entry = entries.findById(productId).orElseThrow();
            // Calls may arrive out of time order; a reservation is never actioned before its request was received,
            // and the capacity manager is asked about the time it is actioned.
            Instant actioned = at.isBefore(request.dateReceived) ? request.dateReceived : at;
            List<StockedInstanceEntity> free = available(entry, actioned, true);
            if (free.size() < request.numberRequested) {
                return;
            }
            request.dateActioned = actioned;
            request.status = Status.RESERVED;
            request.reservedSeq = requests.lastReservedSeq() + 1;
            request.cancellationPolicy = entry.cancellationPolicy;
            free.subList(0, request.numberRequested).forEach(stocked -> stocked.reservedBy = request.id);
            requests.saveAndFlush(request);
        }
    }

    /**
     * The unreserved instances of {@code entry} that can be reserved, in stock order: for a service, SCHEDULED
     * deliveries its capacity manager releases at {@code at}, or all SCHEDULED ones if {@code at} is null. With
     * {@code forClaiming} the rows are locked for the rest of the transaction (#138), so two requests never claim one.
     */
    private List<StockedInstanceEntity> available(InventoryEntryEntity entry, Instant at, boolean forClaiming) {
        List<StockedInstanceEntity> free = forClaiming
                ? stock.findForUpdateByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(entry.productId)
                : stock.findByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(entry.productId);
        if (!isService(entry)) {
            return free;
        }
        CapacityManager manager = at == null ? null : capacityManagers.named(entry.capacityManager);
        return free.stream().filter(stocked -> onSale(toServiceInstance(stocked), manager, at)).toList();
    }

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

    private static boolean holds(RuleSet policy, RuleContext context) {
        return policy == null || policy.evaluate(context == null ? NO_FACTS : context).value();
    }

    // ---- lookups ----

    private InventoryEntryEntity requireEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return entries.findById(product.identifier()).orElseThrow(
                () -> new NoSuchElementException("the inventory has no entry for " + product.identifier()));
    }

    private StockedInstanceEntity requireInStock(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        return stock.findById(serialNumber.identifier()).orElseThrow(() -> new NoSuchElementException(
                "no instance numbered " + serialNumber.identifier() + " is in stock"));
    }

    private ReservationRequestEntity requireReservation(ReservationIdentifier id) {
        Objects.requireNonNull(id, "id");
        return requests.findById(id.identifier())
                .filter(request -> request.status == Status.RESERVED)
                .orElseThrow(() -> noReservation(id));
    }

    private Optional<Reservation> currentReservation(ReservationIdentifier id) {
        return requests.findById(id.identifier())
                .filter(request -> request.status == Status.RESERVED)
                .map(this::toReservation);
    }

    private static NoSuchElementException noReservation(ReservationIdentifier id) {
        return new NoSuchElementException("no current reservation " + id.identifier());
    }

    // ---- mapping ----

    private static boolean isService(InventoryEntryEntity entity) {
        return entity.serviceType != null;
    }

    private ServiceInventoryEntry toServiceEntry(InventoryEntryEntity entity) {
        return new ServiceInventoryEntry(ProductJson.serviceType(Json.read(entity.serviceType), currencies),
                fromJson(entity.availabilityPolicy), fromJson(entity.cancellationPolicy),
                capacityManagers.named(entity.capacityManager));
    }

    private ServiceInstance toServiceInstance(StockedInstanceEntity stocked) {
        return ProductJson.serviceInstance(Json.read(stocked.serviceInstance),
                ProductJson.productInstance(Json.read(stocked.instance), currencies), currencies);
    }

    private ProductType typeOf(InventoryEntryEntity entity) {
        return ProductJson.productType(Json.read(entity.productType), currencies);
    }

    private InventoryEntry toEntry(InventoryEntryEntity entity) {
        RestockPolicy restock = entity.restockRules == null ? null : new RestockPolicy(
                RuleSetJson.fromJson(entity.restockRules), RuleContextJson.fromJson(entity.restockContext));
        return new InventoryEntry(typeOf(entity), fromJson(entity.availabilityPolicy),
                fromJson(entity.cancellationPolicy), restock);
    }

    private ReservationRequestEntity toEntity(ReservationRequest request) {
        ReservationRequestEntity entity =
                new ReservationRequestEntity(request.id().identifier(), request.product().identifier());
        entity.seq = requests.lastSeq() + 1;
        entity.dateReceived = request.dateReceived();
        entity.numberRequested = request.numberRequested();
        entity.requester = Json.write(LibraryJson.partySummary(request.requester()));
        entity.receivers = Json.write(Json.array(request.receivers(), LibraryJson::partySummary));
        entity.context = request.context() == null ? null : RuleContextJson.toJson(request.context());
        entity.status = Status.WAITING;
        return entity;
    }

    private static ReservationRequest toRequest(ReservationRequestEntity entity) {
        List<PartySummary> receivers = Json.list(Json.read(entity.receivers), LibraryJson::partySummary);
        return new ReservationRequest(new ReservationIdentifier(entity.id), new ProductIdentifier(entity.productId),
                entity.dateReceived, entity.numberRequested, LibraryJson.partySummary(Json.read(entity.requester)),
                receivers, entity.context == null ? null : RuleContextJson.fromJson(entity.context));
    }

    private Reservation toReservation(ReservationRequestEntity entity) {
        List<SerialNumber> instances = stock.findByReservedByOrderByArrivedAscSeqAsc(entity.id).stream()
                .map(stocked -> new SerialNumber(stocked.serialNumber))
                .toList();
        return new Reservation(toRequest(entity), entity.dateActioned, instances, fromJson(entity.cancellationPolicy));
    }

    private static String toJson(RuleSet rules) {
        return rules == null ? null : RuleSetJson.toJson(rules);
    }

    private static RuleSet fromJson(String json) {
        return json == null ? null : RuleSetJson.fromJson(json);
    }
}
