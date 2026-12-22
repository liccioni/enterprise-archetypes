package dev.archetypes.inventory;

import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleSet;
import java.util.Objects;

/**
 * The stock of one product type kept in an {@link Inventory}, with the rules for reserving and cancelling it
 * (§8.4–8.5, §8.8).
 *
 * <p>The book links an entry to its product instances; here the inventory holds the instances, so an entry is a
 * plain value describing how they may be reserved.
 *
 * @param type the product type whose instances the entry holds; an inventory has one entry per type
 * @param availabilityPolicy rules a reservation request's context must satisfy before it is accepted; nullable,
 *     meaning anyone may reserve
 * @param cancellationPolicy rules a cancellation's context must satisfy; copied to each reservation made from this
 *     entry; nullable, meaning a reservation may always be cancelled
 * @param restockPolicy when the stock needs reordering (§8.5); nullable, meaning never
 */
public record InventoryEntry(
        ProductType type, RuleSet availabilityPolicy, RuleSet cancellationPolicy, RestockPolicy restockPolicy) {

    public InventoryEntry {
        Objects.requireNonNull(type, "type");
    }

    /** An entry for {@code type} with no restock policy. */
    public InventoryEntry(ProductType type, RuleSet availabilityPolicy, RuleSet cancellationPolicy) {
        this(type, availabilityPolicy, cancellationPolicy, null);
    }

    /** An entry for {@code type} with no policies. */
    public InventoryEntry(ProductType type) {
        this(type, null, null, null);
    }
}
