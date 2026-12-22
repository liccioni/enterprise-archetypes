package dev.archetypes.inventory;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The goods a business holds for sale, one entry per product type, and the reservations made against them (§8.4,
 * §8.8–8.9, Tables 8.2 and 8.3).
 *
 * <p>Instances held in stock must have a serial number, since reservations refer to them by it. The inventory, not
 * the instance, records which instances are reserved. A query about a product type the inventory has no entry for
 * gives an empty result; an operation on an unknown serial number or reservation gives
 * {@link java.util.NoSuchElementException}.
 *
 * <p>Requests that can't be met wait in a list served first come, first served by date received, and in full or not
 * at all: an earlier request that can't be met holds up later ones for the same product type. The list is tried
 * again whenever instances are added or a reservation is cancelled.
 *
 * <p>An entry is linked to the purchase orders bringing more of its type (§8.5). It holds their identifiers, not the
 * orders, since an order changes with every receipt; the queries that need an order's current state take the
 * {@link OrderManager} that keeps it.
 *
 * <p>An entry is for goods or for a service (§8.6), never both. A service's deliveries are stocked as their product
 * instances, so reservations work as for goods, and the inventory also keeps each delivery's current
 * {@link ServiceInstance}, with its status and scheduled times, under the same serial number. Only a SCHEDULED
 * delivery can be reserved, and only when the entry's {@link CapacityManager} releases it at the time of reserving.
 * A type's kind is settled by the first entry for it: a plain {@link ProductInstance} of a service's product type
 * added before any service entry exists creates an entry for goods, and the type then can't hold deliveries.
 */
public interface Inventory {

    /**
     * Adds an entry, or replaces the policies of the entry for the same product type, keeping its stock.
     *
     * @throws IllegalArgumentException (§8.6) if the type has a service entry
     */
    void addInventoryEntry(InventoryEntry entry);

    /**
     * Removes the entry for {@code product}.
     *
     * @throws java.util.NoSuchElementException if there is no such entry
     * @throws dev.archetypes.common.RuleViolationException (§8.4) if the entry still holds stock or has requests
     *     waiting
     */
    void removeInventoryEntry(ProductIdentifier product);

    // The book's findInventoryEntry returns an array; with one entry per product type an Optional is enough.
    Optional<InventoryEntry> findInventoryEntry(ProductIdentifier product);

    /** The product types that have an entry, in the order their entries were added. */
    List<ProductType> productTypes();

    /**
     * Puts {@code instance} in stock as arriving at {@code at}, creating an entry with no policies if its type has
     * none (Table 8.2), then serves the waiting list; a reservation made then is actioned at {@code at}.
     *
     * @throws IllegalArgumentException (§8.9) if the instance has no serial number, or one already in stock; (§8.6)
     *     if its type has a service entry, whose deliveries are added by {@link #addServiceInstance}
     */
    void addProductInstance(ProductInstance instance, Instant at);

    /**
     * Takes an instance out of stock, e.g. when it is sold.
     *
     * @throws java.util.NoSuchElementException if no instance with that serial number is in stock
     * @throws dev.archetypes.common.RuleViolationException (§8.9) if the instance is reserved
     */
    void removeProductInstance(SerialNumber serialNumber);

    /** The instances of {@code product} in stock, oldest arrival first. */
    List<ProductInstance> productInstances(ProductIdentifier product);

    /**
     * How many instances of {@code product} are in stock and unreserved; for a service, SCHEDULED deliveries only,
     * whether or not the capacity manager would release them (see {@link #availableServiceInstances}).
     */
    int numberAvailable(ProductIdentifier product);

    /** How many instances of {@code product} are in stock and reserved. */
    int numberReserved(ProductIdentifier product);

    /**
     * Reserves {@code request.numberRequested()} available instances, oldest arrival first, actioned at {@code at};
     * or, if there aren't enough or earlier requests for the same product type are waiting, puts the request on the
     * waiting list (§8.9).
     *
     * @throws IllegalArgumentException if the request's identifier has been used before, even by a reservation since
     *     fulfilled or cancelled, or
     *     {@code at} is before the request was received
     * @throws java.util.NoSuchElementException if there is no entry for the product type, or the availability policy
     *     needs a fact the request's context lacks
     * @throws dev.archetypes.common.RuleViolationException (§8.8) if the request fails the availability policy
     */
    ReservationOutcome makeReservation(ReservationRequest request, Instant at);

    /**
     * Cancels a reservation if its cancellation policy allows (§8.9, Table 8.3); its instances become available and
     * the waiting list is served, actioned at {@code at}. A request still on the waiting list is withdrawn instead, with
     * no policy check (nothing is held yet), and the requests behind it are served if they now can be.
     *
     * @param cancellationContext the facts the policy is checked against; nullable, meaning none
     * @return {@code false}, changing nothing, if the policy forbids it
     * @throws java.util.NoSuchElementException if there is no such reservation or waiting request, or the policy needs
     *     a fact the context lacks
     * @throws IllegalArgumentException if {@code at} is before the reservation was actioned
     */
    boolean cancelReservation(ReservationIdentifier id, RuleContext cancellationContext, Instant at);

    /**
     * Delivers a reservation: its instances leave stock and the reservation ends.
     *
     * @throws java.util.NoSuchElementException if there is no such reservation
     */
    void fulfilReservation(ReservationIdentifier id);

    /** The current reservation made from the request {@code id}; empty if it is waiting, fulfilled or cancelled. */
    Optional<Reservation> findReservation(ReservationIdentifier id);

    /**
     * Current reservations whose request was received within {@code received}, in the order they were made.
     *
     * @param requesterName the requester's name, ignoring case; nullable, meaning any requester
     */
    List<Reservation> findReservations(ValidityPeriod received, String requesterName);

    /** The requests waiting, in the order they will be served. */
    List<ReservationRequest> waitingList();

    /**
     * Whether an instance in stock is reserved (§8.9). For a delivery this says only whether a reservation holds it:
     * ReservationStatus's two values don't say whether it can be sold, which for a service also depends on its delivery
     * status and the capacity manager ({@link #numberAvailable}, {@link #availableServiceInstances}); so an
     * unreserved delivery that is executing, completed or cancelled is AVAILABLE here but can't be reserved.
     *
     * @throws java.util.NoSuchElementException if no instance with that serial number is in stock
     */
    ReservationStatus reservationStatus(SerialNumber serialNumber);

    // ---- purchase orders and restocking (§8.5) ----

    /**
     * Links a purchase order to the entry of every product type one of its lines orders. Adding it again is harmless,
     * and links any product types an amendment has added since.
     *
     * @throws IllegalArgumentException (§8.5) if it is a sales order
     * @throws java.util.NoSuchElementException if none of its lines is for a product type with an entry
     */
    void addPurchaseOrder(Order purchaseOrder);

    /** The purchase orders linked to the entry for {@code product}, in the order they were first linked. */
    List<OrderIdentifier> purchaseOrders(ProductIdentifier product);

    /**
     * The linked purchase orders, current as {@code orders} keeps them, that are OPEN and have a line for
     * {@code product} not yet fully delivered (§8.5); drafts, closed and cancelled orders, and orders {@code orders}
     * no longer keeps, are left out.
     */
    List<Order> outstandingPurchaseOrders(ProductIdentifier product, OrderManager orders);

    /** Items of {@code product} the outstanding purchase orders still have to bring (§8.5). */
    int quantityOnOrder(ProductIdentifier product, OrderManager orders);

    /**
     * Items of {@code product} still to come on outstanding lines expected on or before {@code date} (§8.5); a line
     * with no expected delivery date isn't counted.
     */
    int quantityExpectedBy(ProductIdentifier product, Instant date, OrderManager orders);

    /**
     * Whether the entry's stock needs reordering: its restock policy's rules evaluated against the policy's context,
     * {@code context} and the facts named on {@link RestockPolicy} (§8.5). The book's {@code restock(context)}.
     *
     * @param context more facts, e.g. a demand forecast; nullable, meaning none
     * @return {@code false} if the entry has no restock policy
     * @throws java.util.NoSuchElementException if there is no entry for {@code product}, or the rules need a fact no
     *     context holds
     * @throws IllegalArgumentException if {@code context} holds a fact the policy's context or the inventory supplies
     */
    boolean needsRestock(ProductIdentifier product, RuleContext context, OrderManager orders);

    // ---- services (§8.6–8.7) ----

    /**
     * Adds a service entry, or replaces the service type, policies and capacity manager of the entry for the same
     * type, keeping its stock.
     *
     * @throws IllegalArgumentException (§8.6) if the type has an entry for goods
     */
    void addServiceInventoryEntry(ServiceInventoryEntry entry);

    /** The service entry for {@code product}; empty if it has none or its entry is for goods. */
    Optional<ServiceInventoryEntry> findServiceInventoryEntry(ProductIdentifier product);

    /**
     * Puts a scheduled delivery in stock as arriving at {@code at}, creating a service entry with no policies if its
     * type has none (Table 8.2), then serves the waiting list, as {@link #addProductInstance} does.
     *
     * @throws IllegalArgumentException (§8.6) if the delivery isn't SCHEDULED or its type has an entry for goods;
     *     (§8.9) if its serial number is already in stock
     */
    void addServiceInstance(ServiceInstance serviceInstance, Instant at);

    /**
     * Replaces the delivery in stock with the same serial number by {@code serviceInstance}, a copy made by one of
     * its lifecycle operations (§7.26). A reservation on it stays.
     *
     * @throws java.util.NoSuchElementException if no delivery with that serial number is in stock
     * @throws IllegalArgumentException if the copy is of another service type, or (§8.6) wraps a product instance
     *     differing from the stored one in any field
     * @throws dev.archetypes.common.RuleViolationException (§7.26) if Figure 7.25 can't reach the copy's status from
     *     the stored one, or a copy that isn't SCHEDULED changes the scheduled times
     */
    void updateServiceInstance(ServiceInstance serviceInstance);

    /** The current delivery in stock with {@code serialNumber}; empty if there is none, or it is goods. */
    Optional<ServiceInstance> findServiceInstance(SerialNumber serialNumber);

    /** The deliveries of {@code product} in stock, oldest arrival first; empty for goods. */
    List<ServiceInstance> serviceInstances(ProductIdentifier product);

    /**
     * The deliveries of {@code product} in stock whose time overlaps {@code period}, oldest arrival first: the book's
     * {@code getProductInstances(start, end)}. A delivery's time is its scheduled slot if it has both scheduled
     * times, its one scheduled time if it has one, and otherwise when it was actually delivered (from its start on,
     * if still executing); a walk-in with no scheduled times that hasn't started matches no period.
     */
    List<ServiceInstance> serviceInstances(ProductIdentifier product, ValidityPeriod period);

    /**
     * The slots of {@code product} on sale at {@code at}: the deliveries {@link #serviceInstances(ProductIdentifier,
     * ValidityPeriod)} finds that are SCHEDULED, unreserved, and released by the entry's capacity manager at
     * {@code at} (§8.7).
     */
    List<ServiceInstance> availableServiceInstances(ProductIdentifier product, ValidityPeriod period, Instant at);
}
