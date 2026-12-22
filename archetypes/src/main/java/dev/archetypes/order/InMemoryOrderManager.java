package dev.archetypes.order;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** An {@link OrderManager} held in memory, keeping orders in the order they were added. Not thread-safe. */
public final class InMemoryOrderManager implements OrderManager {

    private final Map<OrderIdentifier, Order> orders = new LinkedHashMap<>();

    @Override
    public void addOrder(Order order) {
        Objects.requireNonNull(order, "order");
        if (orders.containsKey(order.id())) {
            throw new IllegalArgumentException("order already kept: " + order.id().identifier());
        }
        orders.put(order.id(), order);
    }

    @Override
    public Order saveDraft(Order order) {
        Objects.requireNonNull(order, "order");
        Order stored = require(order.id());
        if (stored.status() != OrderStatus.INITIALIZING || order.status() != OrderStatus.INITIALIZING) {
            throw new RuleViolationException("§9.13",
                    "only a draft is saved directly; an opened order changes through events");
        }
        orders.put(order.id(), order);
        return order;
    }

    @Override
    public Order process(OrderIdentifier orderId, OrderEvent event) {
        return change(orderId, order -> order.accept(event));
    }

    @Override
    public Order rejectItems(OrderIdentifier orderId, String despatchOrDeliveryIdentifier,
            OrderLineIdentifier lineId, List<RejectedItem> rejectedItems) {
        return change(orderId, order -> order.rejectItems(despatchOrDeliveryIdentifier, lineId, rejectedItems));
    }

    @Override
    public Order markAssessed(OrderIdentifier orderId, String deliveryIdentifier, OrderLineIdentifier lineId) {
        return change(orderId, order -> order.markAssessed(deliveryIdentifier, lineId));
    }

    @Override
    public Order returnItems(OrderIdentifier orderId, CancelEvent cancellation, List<ReturnedItem> returnedItems) {
        return change(orderId, order -> order.returnItems(cancellation, returnedItems));
    }

    @Override
    public Order returnItems(
            OrderIdentifier orderId, AmendOrderLineEvent amendment, List<ReturnedItem> returnedItems) {
        return change(orderId, order -> order.returnItems(amendment, returnedItems));
    }

    private Order change(OrderIdentifier orderId, UnaryOperator<Order> change) {
        Order changed = change.apply(require(orderId));
        orders.put(orderId, changed);
        return changed;
    }

    @Override
    public boolean removeOrder(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        Order stored = orders.get(orderId);
        if (stored == null) {
            return false;
        }
        if (stored.status() != OrderStatus.INITIALIZING) {
            throw new RuleViolationException("§9.12", "a " + stored.status() + " order can't be removed");
        }
        orders.remove(orderId);
        return true;
    }

    @Override
    public Optional<Order> findOrder(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return Optional.ofNullable(orders.get(orderId));
    }

    @Override
    public List<Order> findOrders(PartyIdentifier party, PartySummaryRoleInOrder role) {
        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(role, "role");
        return orders.values().stream()
                .filter(order -> summaries(order, role).anyMatch(summary -> party.equals(summary.identifier())))
                .toList();
    }

    @Override
    public List<Order> findOrders(ValidityPeriod created) {
        Objects.requireNonNull(created, "created");
        return orders.values().stream().filter(order -> created.contains(order.dateCreated())).toList();
    }

    private static Stream<PartySummary> summaries(Order order, PartySummaryRoleInOrder role) {
        return switch (role) {
            case ORDER_RECEIVER -> Stream.ofNullable(order.orderReceiver()).map(DeliveryReceiver::summary);
            case ORDER_LINE_RECEIVER -> order.lines().stream()
                    .map(OrderLine::receiver)
                    .filter(Objects::nonNull)
                    .map(DeliveryReceiver::summary);
            default -> Stream.ofNullable(order.parties().get(role));
        };
    }

    private Order require(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        Order order = orders.get(orderId);
        if (order == null) {
            throw new NoSuchElementException("no order " + orderId.identifier());
        }
        return order;
    }
}
