package dev.archetypes.example.spring.order;

import dev.archetypes.example.persistence.support.Columns;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.PartySummaryRoleInOrder;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The persistence shape of an {@link dev.archetypes.order.Order}, keyed by its identifier (Decision 4). Parties,
 * lines and charges are relational so the manager's finders run in SQL; the event trail is one JSON array
 * (Decision 5). Status and the derived counts and amounts are not stored: the library recomputes them from the
 * trail on load. Never leaves {@link JpaOrderManager}.
 */
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    @Column(length = 100)
    String id;

    /** The order orders were added in, so finders list them as the in-memory manager does. */
    @Column(nullable = false)
    long seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    OrderKind kind;

    @Column(nullable = false, columnDefinition = Columns.INSTANT)
    Instant dateCreated;

    @Column(length = 200)
    String salesChannel;

    @Lob
    String termsAndConditions;

    /** The summaries playing the non-receiver roles. */
    @ElementCollection
    @CollectionTable(name = "order_party", joinColumns = @JoinColumn(name = "order_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "role", length = 30)
    Map<PartySummaryRoleInOrder, PartySummaryEmbeddable> parties = new EnumMap<>(PartySummaryRoleInOrder.class);

    @Embedded
    DeliveryReceiverEmbeddable orderReceiver;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "order_id", nullable = false)
    @OrderColumn(name = "list_index")
    List<OrderLineEntity> lines = new ArrayList<>();

    /** Charges on the order as a whole. */
    @ElementCollection
    @CollectionTable(name = "order_charge", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "list_index")
    List<ChargeLineEmbeddable> charges = new ArrayList<>();

    @Column(columnDefinition = Columns.INSTANT)
    Instant dateSent;

    @Column(columnDefinition = Columns.INSTANT)
    Instant datePurchaseOrderReceived;

    @Column(length = 200)
    String customerPurchaseOrderReference;

    /** The event trail, oldest first, as written by {@link OrderEventsJson}. */
    @Lob
    @Column(nullable = false)
    String events;

    protected OrderEntity() {}

    OrderEntity(String id, OrderKind kind, Instant dateCreated) {
        this.id = id;
        this.kind = kind;
        this.dateCreated = dateCreated;
    }

    /**
     * Makes this managed row hold what {@code other} holds, keeping its own place in the order. Collections are
     * changed in place, so JPA deletes the old child rows and inserts the new ones.
     */
    void replaceWith(OrderEntity other) {
        kind = other.kind;
        dateCreated = other.dateCreated;
        salesChannel = other.salesChannel;
        termsAndConditions = other.termsAndConditions;
        parties.clear();
        parties.putAll(other.parties);
        orderReceiver = other.orderReceiver;
        lines.clear();
        lines.addAll(other.lines);
        charges.clear();
        charges.addAll(other.charges);
        dateSent = other.dateSent;
        datePurchaseOrderReceived = other.datePurchaseOrderReceived;
        customerPurchaseOrderReference = other.customerPurchaseOrderReference;
        events = other.events;
    }
}
