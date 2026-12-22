package dev.archetypes.example.spring.inventory;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.inventory.ReservationRequestEntity.Status;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.example.spring.persistence.LibraryJson;
import dev.archetypes.example.spring.product.ProductJson;
import dev.archetypes.example.spring.rule.RuleContextJson;
import dev.archetypes.example.spring.rule.RuleSetJson;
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
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * An {@link Inventory} of goods backed by JPA. It behaves as {@code InMemoryInventory} does for goods, as
 * {@code JpaInventoryTest} checks by rerunning the in-memory inventory's test cases against it: the same exceptions for the same misuse, stock oldest arrival first, the waiting list served first come, first
 * served and in full or not at all, reservations listed in the order made, and a request identifier never reused.
 *
 * <p>Services are not stored (Phase 7v plan, Decision 8): a {@link dev.archetypes.inventory.CapacityManager} is behaviour, not data.
 * The service queries answer as for an inventory with no service entries, and the operations that would add or change
 * one throw {@link UnsupportedOperationException}.
 *
 * <p>Known gaps against the in-memory inventory, which accepts all of these:
 * <ul>
 *   <li>a product type or instance priced in a currency the app's {@link CurrencyRegistry} doesn't know is refused
 *       with {@link NoSuchElementException}, since its row couldn't be read back;
 *   <li>an instance whose sale price is an {@code ArbitraryPrice}, or whose batch, is signed with a
 *       {@link dev.archetypes.party.PartyAuthentication} other than the app's own {@code AppAuthentication} is
 *       refused with {@link IllegalArgumentException}, as {@link LibraryJson#signature} refuses it;
 *   <li>the {@code seq} counters are read and incremented without locking, so like it this assumes one writer;
 *   <li>{@code findReservations} loads every current reservation and filters in Java.
 * </ul>
 */
@Component
@Transactional
public class JpaInventory implements Inventory {

    private static final RuleContext NO_FACTS = RuleContext.named("no facts");
    private static final String NO_SERVICES = "services aren't stored in this app yet (Phase 7v, Decision 8): a"
            + " capacity manager is behaviour, not data";

    private final InventoryEntryRepository entries;
    private final StockRepository stock;
    private final ReservationRequestRepository requests;
    private final UsedReservationIdentifierRepository usedIdentifiers;
    private final CurrencyRegistry currencies;

    JpaInventory(InventoryEntryRepository entries, StockRepository stock, ReservationRequestRepository requests,
            UsedReservationIdentifierRepository usedIdentifiers, CurrencyRegistry currencies) {
        this.entries = entries;
        this.stock = stock;
        this.requests = requests;
        this.usedIdentifiers = usedIdentifiers;
        this.currencies = currencies;
    }

    @Override
    public void addInventoryEntry(InventoryEntry entry) {
        Objects.requireNonNull(entry, "entry");
        InventoryEntryEntity entity = entries.findById(entry.type().id().identifier()).orElseGet(() -> {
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
        entries.save(entity);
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
        if (!entries.existsById(instance.type().id().identifier())) {
            addInventoryEntry(new InventoryEntry(instance.type()));
        }
        stock.save(new StockedInstanceEntity(serial.identifier(), instance.type().id().identifier(),
                stock.lastSeq() + 1, at, Json.write(ProductJson.productInstance(instance, currencies))));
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

    // ---- services (§8.6–8.7): not stored in this phase ----

    @Override
    public void addServiceInventoryEntry(ServiceInventoryEntry entry) {
        throw new UnsupportedOperationException(NO_SERVICES);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceInventoryEntry> findServiceInventoryEntry(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return Optional.empty();
    }

    @Override
    public void addServiceInstance(ServiceInstance serviceInstance, Instant at) {
        throw new UnsupportedOperationException(NO_SERVICES);
    }

    @Override
    public void updateServiceInstance(ServiceInstance serviceInstance) {
        throw new UnsupportedOperationException(NO_SERVICES);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceInstance> findServiceInstance(SerialNumber serialNumber) {
        Objects.requireNonNull(serialNumber, "serialNumber");
        return Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> serviceInstances(ProductIdentifier product) {
        Objects.requireNonNull(product, "product");
        return List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> serviceInstances(ProductIdentifier product, ValidityPeriod period) {
        Objects.requireNonNull(period, "period");
        return serviceInstances(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceInstance> availableServiceInstances(
            ProductIdentifier product, ValidityPeriod period, Instant at) {
        Objects.requireNonNull(at, "at");
        return serviceInstances(product, period);
    }

    // ---- the waiting list ----

    /** Meets waiting requests for {@code productId} in order, stopping at the first that can't be met in full. */
    private void serveWaitingList(String productId, Instant at) {
        while (true) {
            Optional<ReservationRequestEntity> next =
                    requests.findFirstByStatusAndProductIdOrderByDateReceivedAscSeqAsc(Status.WAITING, productId);
            if (next.isEmpty()) {
                return;
            }
            ReservationRequestEntity request = next.get();
            List<StockedInstanceEntity> free =
                    stock.findByProductIdAndReservedByIsNullOrderByArrivedAscSeqAsc(productId);
            if (free.size() < request.numberRequested) {
                return;
            }
            // Calls may arrive out of time order; a reservation is never actioned before its request was received.
            request.dateActioned = at.isBefore(request.dateReceived) ? request.dateReceived : at;
            request.status = Status.RESERVED;
            request.reservedSeq = requests.lastReservedSeq() + 1;
            request.cancellationPolicy = entries.findById(productId).orElseThrow().cancellationPolicy;
            free.subList(0, request.numberRequested).forEach(stocked -> stocked.reservedBy = request.id);
            requests.saveAndFlush(request);
        }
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
