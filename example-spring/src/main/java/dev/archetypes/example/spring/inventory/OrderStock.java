package dev.archetypes.example.spring.inventory;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.Reservation;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.ReceiptEvent;
import dev.archetypes.order.ReceiptLine;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.RuleContext;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies orders to stock (Phase 16, §8.5, §8.9): opening a sales order reserves its stock-tracked products (or puts
 * it on the waiting list), despatching delivers the reservation, cancelling releases it, closing is refused while it
 * holds stock, and receiving a purchase order adds its items to stock. A product is stock-tracked when it has an
 * inventory entry; other products are left alone.
 *
 * <p>Called after the order manager has processed an event, in the same transaction, so a refusal here rolls the
 * order event back. Whether it is called directly or from an application event is the startup choice
 * {@code archetypes.inventory.wiring}.
 */
@Component
@Transactional
public class OrderStock {

    /** The fact the cancellation policy may weigh: whether the order has been paid for. */
    public static final String PAID = "paid";

    /**
     * What became of one stock-tracked product on a sales order; for a service (Phase 16b), the booked slots too.
     */
    public record ProductStock(ProductIdentifier product, State state, List<SerialNumber> serials, Integer waitingPosition,
            List<Slot> slots) {}

    /** A booked slot of a service, as it is now. */
    public record Slot(SerialNumber serial, Instant scheduledStart, Instant scheduledEnd, ServiceDeliveryStatus status) {}

    public enum State {
        RESERVED,
        WAITING,
        FULFILLED,
        CANCELLED
    }

    private final JpaInventory inventory;
    private final ProductCatalog catalog;
    private final OrderStockRequestRepository requests;
    private final SerialNumberHighWaterRepository highWater;

    OrderStock(JpaInventory inventory, ProductCatalog catalog, OrderStockRequestRepository requests,
            SerialNumberHighWaterRepository highWater) {
        this.inventory = inventory;
        this.catalog = catalog;
        this.requests = requests;
        this.highWater = highWater;
    }

    /**
     * A booked slot was cancelled (bug #96): the reservation holding it goes back to the waiting list at its place, so
     * its order is given the next slot on sale or waits for one, instead of holding a slot that can't be delivered.
     */
    public void slotCancelled(SerialNumber serial, Instant at) {
        inventory.findReservations(ValidityPeriod.ALWAYS, null).stream()
                .filter(reservation -> reservation.instances().contains(serial))
                .findFirst()
                .ifPresent(reservation -> inventory.requeue(reservation.id(), at));
    }

    /** Serves {@code product}'s waiting requests that what is on sale at {@code at} can meet in full, in order (#95). */
    public List<ReservationIdentifier> serveWaitingList(ProductIdentifier product, Instant at) {
        return inventory.serveWaitingList(product, at);
    }

    /** Serves the waiting lists of the stock-tracked products on {@code order}, before it is shown. */
    public void serveWaitingFor(Order order, Instant at) {
        trackedQuantities(order).keySet().forEach(product -> inventory.serveWaitingList(product, at));
    }

    /** Registers a new purchase order with a stock-tracked line, so it counts as on order once it is open. */
    public void orderAdded(Order order) {
        if (order.kind() == OrderKind.PURCHASE && !trackedQuantities(order).isEmpty()) {
            inventory.addPurchaseOrder(order);
        }
    }

    /**
     * Applies {@code event}, which turned {@code before} into {@code after}, to stock.
     *
     * @throws RuleViolationException if stock refuses it; the caller's transaction then rolls back
     */
    public void eventProcessed(Order before, Order after, OrderEvent event, Instant at) {
        if (after.kind() == OrderKind.PURCHASE) {
            if (event instanceof ReceiptEvent receipt) {
                receive(after, receipt, at);
            } else if (event instanceof AmendOrderLineEvent) {
                orderAdded(after); // a tracked line added by amendment is on order too; registering twice is a no-op
            }
            return;
        }
        if (event instanceof AmendOrderLineEvent amendment) {
            refuseHeldAmendment(before, amendment);
            return;
        }
        Map<ProductIdentifier, Integer> tracked = trackedQuantities(after);
        if (tracked.isEmpty()) {
            return;
        }
        switch (event) {
            case OpenEvent ignored -> tracked.forEach((product, number) -> reserve(after, product, number, at));
            case DespatchEvent despatch -> despatch(after, despatch, tracked);
            case CancelEvent ignored -> cancel(after, tracked, at);
            case CloseEvent ignored -> refuseWhileHeld(after, tracked);
            default -> {}
        }
    }

    /** What became of each stock-tracked product on {@code order}; empty for purchase orders and before opening. */
    @Transactional(readOnly = true)
    public List<ProductStock> stockOf(Order order) {
        if (order.kind() != OrderKind.SALES) {
            return List.of();
        }
        List<ProductStock> stock = new ArrayList<>();
        trackedQuantities(order).keySet().forEach(product -> state(order, product).ifPresent(stock::add));
        return stock;
    }

    private Optional<ProductStock> state(Order order, ProductIdentifier product) {
        ReservationIdentifier id = reservationId(order, product);
        if (!everRequested(id)) {
            return Optional.empty();
        }
        Optional<Reservation> reservation = inventory.findReservation(id);
        if (reservation.isPresent()) {
            List<SerialNumber> serials = reservation.get().instances();
            List<Slot> slots = serials.stream()
                    .flatMap(serial -> inventory.findServiceInstance(serial).stream())
                    .map(slot -> new Slot(slot.serialNumber(), slot.scheduledStart(), slot.scheduledEnd(), slot.status()))
                    .toList();
            return Optional.of(new ProductStock(product, State.RESERVED, serials, null, slots));
        }
        int position = waitingPosition(id);
        if (position > 0) {
            return Optional.of(new ProductStock(product, State.WAITING, List.of(), position, List.of()));
        }
        boolean despatched = order.lines().stream()
                .anyMatch(line -> line.productType().equals(product) && order.numberDespatched(line.id()) > 0);
        return Optional.of(new ProductStock(product, despatched ? State.FULFILLED : State.CANCELLED, List.of(), null,
                List.of()));
    }

    private void reserve(Order order, ProductIdentifier product, int number, Instant at) {
        // An open order always has a purchaser (§9.12); the receiver is the order's, else the purchaser.
        PartySummary requester = order.parties().get(PartySummaryRoleInOrder.PURCHASER);
        PartySummary receiver = Optional.ofNullable(order.orderReceiver()).map(DeliveryReceiver::summary)
                .orElse(requester);
        ReservationIdentifier id = reservationId(order, product);
        inventory.makeReservation(new ReservationRequest(id, product, at, number, requester, List.of(receiver), null), at);
        requests.save(new OrderStockRequestEntity(id.identifier(), order.id().identifier()));
    }

    private void despatch(Order order, DespatchEvent despatch, Map<ProductIdentifier, Integer> tracked) {
        Set<ProductIdentifier> touched = new LinkedHashSet<>();
        for (DespatchLine sent : despatch.lines()) {
            ProductIdentifier product = order.line(sent.line()).orElseThrow().productType();
            if (tracked.containsKey(product)) {
                touched.add(product);
            }
        }
        for (ProductIdentifier product : touched) {
            ReservationIdentifier id = reservationId(order, product);
            if (!everRequested(id)) {
                continue;
            }
            if (waitingPosition(id) > 0) {
                throw new RuleViolationException("§8.9", "order " + order.id().identifier() + " is waiting for stock of "
                        + product.identifier());
            }
            for (OrderLine line : order.lines()) {
                if (line.productType().equals(product) && order.numberOutstanding(line.id()) > 0) {
                    throw new RuleViolationException("§8.9", "every line of " + product.identifier()
                            + " must be despatched in full at once: its reservation is delivered whole");
                }
            }
            inventory.fulfilReservation(id);
        }
    }

    private void cancel(Order order, Map<ProductIdentifier, Integer> tracked, Instant at) {
        RuleContext facts = RuleContext.named("cancelling order " + order.id().identifier())
                .withProposition(PAID, order.amountPaid().amount().signum() > 0);
        for (ProductIdentifier product : tracked.keySet()) {
            ReservationIdentifier id = reservationId(order, product);
            if (holds(id) && !inventory.cancelReservation(id, facts, at)) {
                throw new RuleViolationException("§8.9", "the cancellation policy of " + product.identifier()
                        + " doesn't allow cancelling order " + order.id().identifier());
            }
        }
    }

    /**
     * Refuses amending a line of a stock-tracked product while the order holds that product's stock, and refuses ever
     * adding or raising a tracked quantity on an open order (Phase 17): the reservation was made for the old quantities
     * when the order opened, and the library can neither change a reservation in part nor make a second one for the
     * same order and product. Lowering or removing a line whose stock is no longer held is fine.
     */
    private void refuseHeldAmendment(Order before, AmendOrderLineEvent amendment) {
        Optional<OrderLine> old = amendment.target() == null ? Optional.empty() : before.line(amendment.target());
        Set<ProductIdentifier> products = new LinkedHashSet<>();
        old.map(OrderLine::productType).ifPresent(products::add);
        OrderLine replacement = amendment.newOrderLine();
        if (replacement != null) {
            products.add(replacement.productType());
        }
        for (ProductIdentifier product : products) {
            if (holds(reservationId(before, product))) {
                throw new RuleViolationException("§8.9", "order " + before.id().identifier() + " holds stock of "
                        + product.identifier() + ": release its stock first (despatch or cancel) to amend it");
            }
        }
        if (replacement != null) {
            boolean tracked = inventory.findInventoryEntry(replacement.productType()).isPresent();
            boolean raised = old.filter(line -> line.productType().equals(replacement.productType())
                    && line.numberOrdered() >= replacement.numberOrdered()).isEmpty();
            if (tracked && raised) {
                throw new RuleViolationException("§8.9", "order " + before.id().identifier() + " is open: "
                        + replacement.productType().identifier()
                        + " is stock-tracked, so its quantity can only be lowered once the order is open");
            }
        }
    }

    /**
     * Refuses rejecting items on a purchase order's line of a stock-tracked product (Phase 17): receiving them already
     * added them to stock, and receiving them again would add them twice.
     */
    public void refuseRejection(Order order, OrderLineIdentifier lineId) {
        if (order.kind() != OrderKind.PURCHASE) {
            return;
        }
        Optional<ProductIdentifier> product = order.line(lineId).map(OrderLine::productType)
                .filter(type -> inventory.findInventoryEntry(type).isPresent());
        if (product.isPresent()) {
            throw new RuleViolationException("§8.9", product.get().identifier()
                    + " is stock-tracked and its delivery is already in stock: items can't be rejected on it");
        }
    }

    private void refuseWhileHeld(Order order, Map<ProductIdentifier, Integer> tracked) {
        for (ProductIdentifier product : tracked.keySet()) {
            if (holds(reservationId(order, product))) {
                throw new RuleViolationException("§8.9", "order " + order.id().identifier() + " still holds stock of "
                        + product.identifier() + ": despatch or cancel it first");
            }
        }
    }

    private void receive(Order order, ReceiptEvent receipt, Instant at) {
        for (ReceiptLine received : receipt.lines()) {
            OrderLine line = order.line(received.line()).orElseThrow();
            if (inventory.findInventoryEntry(line.productType()).isPresent()) {
                addInstances(line.productType(), received.numberAccepted(), at);
            }
        }
    }

    /** Adds {@code count} new instances of {@code product}, numbered after its highest serial number, at {@code at}. */
    public void addInstances(ProductIdentifier product, int count, Instant at) {
        ProductType type = catalog.findProductTypeByProductIdentifier(product).orElseThrow();
        nextSerials(product, count)
                .forEach(serial -> inventory.addProductInstance(new ProductInstance(serial, type, null, null, null), at));
    }

    /**
     * Schedules {@code count} slots of {@code service}, each {@code length} long, the first at {@code firstStart} and
     * one every {@code every}, numbered like goods, and puts them in stock at {@code at}, which serves the waiting list.
     *
     * @throws IllegalArgumentException (§7.26) if a slot falls outside the service's period of operation; nothing is
     *     added then
     */
    public List<ServiceInstance> addSlots(ServiceType service, Instant firstStart, Duration length, Duration every,
            int count, Instant at) {
        List<SerialNumber> serials = nextSerials(service.id(), count);
        List<ServiceInstance> slots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Instant start = firstStart.plus(every.multipliedBy(i));
            slots.add(ServiceInstance.schedule(service, new ProductInstance(serials.get(i), service.type(), null, null,
                    null), start, start.plus(length)));
        }
        slots.forEach(slot -> inventory.addServiceInstance(slot, at));
        return slots;
    }

    /** The order and reservation holding each booked slot or instance of {@code product}, by serial number. */
    @Transactional(readOnly = true)
    public Map<SerialNumber, Booking> bookings(ProductIdentifier product) {
        // One call for the current reservations and one for the orders behind them, not a lookup per request (#97).
        List<Reservation> reservations = inventory.findReservations(ValidityPeriod.ALWAYS, null).stream()
                .filter(reservation -> reservation.request().product().equals(product)).toList();
        Map<String, String> orderOf = new java.util.HashMap<>();
        requests.findAllById(reservations.stream().map(reservation -> reservation.id().identifier()).toList())
                .forEach(request -> orderOf.put(request.reservationId, request.orderId));
        Map<SerialNumber, Booking> bookings = new LinkedHashMap<>();
        for (Reservation reservation : reservations) {
            String order = orderOf.get(reservation.id().identifier());
            if (order != null) { // a reservation made outside an order has no booking to show
                reservation.instances().forEach(serial -> bookings.put(serial,
                        new Booking(reservation.id(), new OrderIdentifier(order))));
            }
        }
        return bookings;
    }

    /** Which order's reservation holds a booked slot or instance. */
    public record Booking(ReservationIdentifier reservation, OrderIdentifier order) {}

    /** The next {@code count} serial numbers of {@code product}, recorded as given so none is used twice. */
    private List<SerialNumber> nextSerials(ProductIdentifier product, int count) {
        List<SerialNumber> existing = inventory.productInstances(product).stream()
                .map(ProductInstance::serialNumber).toList();
        int highestGiven = highWater.findById(product.identifier()).map(mark -> mark.highest).orElse(0);
        List<SerialNumber> serials = SerialNumbers.next(product.identifier(), existing, highestGiven, count);
        highWater.save(new SerialNumberHighWaterEntity(product.identifier(),
                SerialNumbers.numberOf(product.identifier(), serials.getLast())));
        return serials;
    }

    /** Whether the order ever asked for this stock: an order opened before its product was tracked never did. */
    private boolean everRequested(ReservationIdentifier id) {
        return requests.existsById(id.identifier());
    }

    private boolean holds(ReservationIdentifier id) {
        return inventory.findReservation(id).isPresent() || waitingPosition(id) > 0;
    }

    /** 1-based position among the requests waiting for the same product; 0 if not waiting. */
    private int waitingPosition(ReservationIdentifier id) {
        List<ReservationRequest> waiting = inventory.waitingList();
        Optional<ReservationRequest> request = waiting.stream().filter(r -> r.id().equals(id)).findFirst();
        if (request.isEmpty()) {
            return 0;
        }
        ProductIdentifier product = request.get().product();
        List<ReservationRequest> forProduct = waiting.stream().filter(r -> r.product().equals(product)).toList();
        return forProduct.indexOf(request.get()) + 1;
    }

    /** Quantities of each stock-tracked product on {@code order}, summed over its lines, in line order. */
    private Map<ProductIdentifier, Integer> trackedQuantities(Order order) {
        Map<ProductIdentifier, Integer> tracked = new LinkedHashMap<>();
        for (OrderLine line : order.lines()) {
            if (inventory.findInventoryEntry(line.productType()).isPresent()) {
                tracked.merge(line.productType(), line.numberOrdered(), Integer::sum);
            }
        }
        return tracked;
    }

    /**
     * The id of the order's reservation of {@code product}: a name-based UUID of both ids, so it is always a valid
     * reservation id and two products never share one, whatever characters their ids hold.
     */
    static ReservationIdentifier reservationId(Order order, ProductIdentifier product) {
        String name = order.id().identifier() + "\0" + product.identifier();
        return new ReservationIdentifier(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString());
    }
}
