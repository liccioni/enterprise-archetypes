package dev.archetypes.order;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import java.util.List;
import java.util.Optional;

/**
 * Keeps orders and passes events to them (§9.10).
 *
 * <p>Common failures: an unknown order gives {@link java.util.NoSuchElementException}; an event the order refuses
 * gives {@link dev.archetypes.common.RuleViolationException} and leaves the stored order unchanged.
 */
public interface OrderManager {

    /** @throws IllegalArgumentException if an order with that identifier is already kept */
    void addOrder(Order order);

    /**
     * Replaces a stored draft with a new version of it, both INITIALIZING.
     *
     * @throws dev.archetypes.common.RuleViolationException (§9.13) if either version is no longer INITIALIZING
     */
    Order saveDraft(Order order);

    /** Has the order accept {@code event} and stores the result, which it returns. */
    Order process(OrderIdentifier orderId, OrderEvent event);

    /**
     * Records items rejected from an earlier despatch or delivery of a stored order (§9.18–9.19), as {@link
     * Order#rejectItems} does, and stores the result, which it returns. These after-the-fact changes are an
     * extension: the book's order manager lists none. A refusal leaves the stored order unchanged.
     */
    Order rejectItems(OrderIdentifier orderId, String despatchOrDeliveryIdentifier, OrderLineIdentifier lineId,
            List<RejectedItem> rejectedItems);

    /** Records a delivery line as checked (§9.19), as {@link Order#markAssessed} does, and stores the result. */
    Order markAssessed(OrderIdentifier orderId, String deliveryIdentifier, OrderLineIdentifier lineId);

    /**
     * Adds returned items to a cancellation in the stored order's trail (§9.25.4), as {@link
     * Order#returnItems(CancelEvent, List)} does, and stores the result.
     */
    Order returnItems(OrderIdentifier orderId, CancelEvent cancellation, List<ReturnedItem> returnedItems);

    /**
     * Adds returned items to a line amendment in the stored order's trail (§9.28.5), as {@link
     * Order#returnItems(AmendOrderLineEvent, List)} does, and stores the result.
     */
    Order returnItems(OrderIdentifier orderId, AmendOrderLineEvent amendment, List<ReturnedItem> returnedItems);

    /**
     * Discards a draft order.
     *
     * @return {@code false} if no such order is kept
     * @throws dev.archetypes.common.RuleViolationException (§9.12) if the order is no longer INITIALIZING
     */
    boolean removeOrder(OrderIdentifier orderId);

    Optional<Order> findOrder(OrderIdentifier orderId);

    /**
     * Orders in which the party plays {@code role}, matched by {@link
     * dev.archetypes.partyrelationship.PartySummary#identifier()}; a summary with no identifier matches nothing.
     * ORDER_RECEIVER searches the orders' receivers and ORDER_LINE_RECEIVER their lines' receivers.
     */
    List<Order> findOrders(PartyIdentifier party, PartySummaryRoleInOrder role);

    /** Orders created within {@code created}. */
    List<Order> findOrders(ValidityPeriod created);
}
