package dev.archetypes.example.spring.order;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.CancelEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.RejectedItem;
import dev.archetypes.order.ReturnedItem;
import dev.archetypes.party.PartyIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * An {@link OrderManager} backed by JPA. It behaves as {@code InMemoryOrderManager} does (Decision 6): the same
 * exceptions for the same misuse, orders listed in the order they were added, and {@link #process} and the
 * after-the-fact changes storing the new version only if the order accepts the change. The finders run in SQL.
 *
 * <p>Insertion order comes from a {@code seq} column read and incremented without locking, so like the in-memory
 * manager it assumes one writer.
 */
@Component
@Transactional
public class JpaOrderManager implements OrderManager {

    private final OrderRepository orders;
    private final CurrencyRegistry currencies;

    JpaOrderManager(OrderRepository orders, CurrencyRegistry currencies) {
        this.orders = orders;
        this.currencies = currencies;
    }

    @Override
    public void addOrder(Order order) {
        Objects.requireNonNull(order, "order");
        if (orders.existsById(order.id().identifier())) {
            throw new IllegalArgumentException("order already kept: " + order.id().identifier());
        }
        OrderEntity entity = OrderMapper.toEntity(order, currencies);
        entity.seq = orders.lastSeq() + 1;
        orders.save(entity);
    }

    @Override
    public Order saveDraft(Order order) {
        Objects.requireNonNull(order, "order");
        OrderEntity stored = require(order.id());
        if (toOrder(stored).status() != OrderStatus.INITIALIZING || order.status() != OrderStatus.INITIALIZING) {
            throw new RuleViolationException("§9.13",
                    "only a draft is saved directly; an opened order changes through events");
        }
        stored.replaceWith(OrderMapper.toEntity(order, currencies));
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

    /** Stores the order the change makes of the stored one; if the change throws, the stored order is left alone. */
    private Order change(OrderIdentifier orderId, UnaryOperator<Order> change) {
        OrderEntity stored = require(orderId);
        Order changed = change.apply(toOrder(stored));
        stored.replaceWith(OrderMapper.toEntity(changed, currencies));
        return changed;
    }

    @Override
    public boolean removeOrder(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        Optional<OrderEntity> stored = orders.findById(orderId.identifier());
        if (stored.isEmpty()) {
            return false;
        }
        OrderStatus status = toOrder(stored.get()).status();
        if (status != OrderStatus.INITIALIZING) {
            throw new RuleViolationException("§9.12", "a " + status + " order can't be removed");
        }
        orders.delete(stored.get());
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findOrder(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return orders.findById(orderId.identifier()).map(this::toOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findOrders(PartyIdentifier party, PartySummaryRoleInOrder role) {
        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(role, "role");
        String id = party.identifier();
        List<OrderEntity> found = switch (role) {
            case ORDER_RECEIVER -> orders.findByOrderReceiver(id);
            case ORDER_LINE_RECEIVER -> orders.findByLineReceiver(id);
            default -> orders.findByPartyInRole(id, role);
        };
        return found.stream().map(this::toOrder).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findOrders(ValidityPeriod created) {
        Objects.requireNonNull(created, "created");
        Instant from = created.validFrom();
        Instant to = created.validTo();
        List<OrderEntity> found;
        if (from == null && to == null) {
            found = orders.findAllByOrderBySeq();
        } else if (to == null) {
            found = orders.findByDateCreatedGreaterThanEqualOrderBySeq(from);
        } else if (from == null) {
            found = orders.findByDateCreatedLessThanOrderBySeq(to);
        } else {
            found = orders.findByDateCreatedGreaterThanEqualAndDateCreatedLessThanOrderBySeq(from, to);
        }
        return found.stream().map(this::toOrder).toList();
    }

    private OrderEntity require(OrderIdentifier orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return orders.findById(orderId.identifier())
                .orElseThrow(() -> new NoSuchElementException("no order " + orderId.identifier()));
    }

    private Order toOrder(OrderEntity entity) {
        return OrderMapper.toOrder(entity, currencies);
    }
}
