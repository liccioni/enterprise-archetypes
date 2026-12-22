package dev.archetypes.example.spring.inventory;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/**
 * The persistence shape of an {@link dev.archetypes.inventory.InventoryEntry}, keyed by its product type's identifier:
 * the type and the policies as JSON, for a service entry its service type and capacity manager's name, the linked
 * purchase orders as an ordered list of identifiers (Phase 7v plan, Decision 5). Never
 * leaves {@link JpaInventory}.
 */
@Entity
@Table(name = "inventory_entry")
public class InventoryEntryEntity {

    @Id
    @Column(length = 100)
    String productId;

    /** The order entries were added in, so {@code productTypes} lists them as the in-memory inventory does. */
    @Column(nullable = false)
    long seq;

    /** The entry's {@link dev.archetypes.product.ProductType}, as {@code ProductJson} writes it. */
    @Lob
    @Column(nullable = false)
    String productType;

    /** {@code RuleSet} JSON, or {@code null} for none. */
    @Lob
    String availabilityPolicy;

    /** {@code RuleSet} JSON, or {@code null} for none. */
    @Lob
    String cancellationPolicy;

    /** The restock policy's rules as {@code RuleSet} JSON; {@code null} if the entry has no restock policy. */
    @Lob
    String restockRules;

    /** The restock policy's context as {@code RuleContext} JSON; {@code null} if the entry has no restock policy. */
    @Lob
    String restockContext;

    /**
     * For a service entry, its {@link dev.archetypes.product.ServiceType} as {@code ProductJson} writes it; {@code null}
     * for an entry for goods.
     */
    @Lob
    String serviceType;

    /**
     * For a service entry, the bean name of its {@link dev.archetypes.inventory.CapacityManager} among
     * {@link CapacityManagers}; {@code null} for none, and always for an entry for goods.
     */
    @Column(length = 100)
    String capacityManager;

    /** The linked purchase orders' identifiers, first linked first (§8.5). */
    @ElementCollection
    @CollectionTable(name = "inventory_entry_purchase_order", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "list_index")
    @Column(name = "order_id", nullable = false, length = 100)
    List<String> purchaseOrders = new ArrayList<>();

    protected InventoryEntryEntity() {}

    InventoryEntryEntity(String productId) {
        this.productId = productId;
    }
}
