package dev.archetypes.inventory;

import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.RuleSet;
import java.util.Objects;

/**
 * The stock of one service type kept in an {@link Inventory}: deliveries already scheduled and so available to sell,
 * released for sale through an optional {@link CapacityManager} (§8.6–8.7, Figure 8.6).
 *
 * <p>The book makes this a subclass of InventoryEntry; {@code InventoryEntry} is a record, so a service entry is its
 * own record, and {@link #entry()} gives the plain entry it is. It has no restock policy, which belongs to entries
 * for goods (§8.5).
 *
 * @param serviceType the service type whose deliveries the entry holds; an inventory has one entry per type
 * @param availabilityPolicy as {@link InventoryEntry#availabilityPolicy()}; nullable
 * @param cancellationPolicy as {@link InventoryEntry#cancellationPolicy()}; nullable
 * @param capacityManager decides which deliveries are released for sale (§8.7); nullable, meaning all of them
 */
public record ServiceInventoryEntry(
        ServiceType serviceType, RuleSet availabilityPolicy, RuleSet cancellationPolicy,
        CapacityManager capacityManager) {

    public ServiceInventoryEntry {
        Objects.requireNonNull(serviceType, "serviceType");
    }

    /** An entry for {@code serviceType} with no reservation policies. */
    public ServiceInventoryEntry(ServiceType serviceType, CapacityManager capacityManager) {
        this(serviceType, null, null, capacityManager);
    }

    /** An entry for {@code serviceType} with no policies and no capacity manager. */
    public ServiceInventoryEntry(ServiceType serviceType) {
        this(serviceType, null, null, null);
    }

    /** The plain inventory entry this is, with its reservation policies and no restock policy. */
    public InventoryEntry entry() {
        return new InventoryEntry(serviceType.type(), availabilityPolicy, cancellationPolicy, null);
    }
}
