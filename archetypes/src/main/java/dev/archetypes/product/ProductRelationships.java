package dev.archetypes.product;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The product relationships a business keeps (§7.20), and the questions §7.21 asks of them: what a product can be
 * up-sold to, cross-sold with, swapped for or replaced by, and whether two products go together.
 *
 * <p>Relationships are directed from client to suppliers, except compatibility, which the book gives no direction,
 * so {@link #areCompatible} and {@link #areIncompatible} look both ways and a pair can't be both. Not thread-safe.
 */
public final class ProductRelationships {

    private final Set<ProductRelationship> relationships = new LinkedHashSet<>();

    /**
     * Keeps {@code relationship}; keeping an equal one again changes nothing.
     *
     * @throws IllegalArgumentException (§7.20) if it would make a pair both compatible and incompatible
     */
    public void add(ProductRelationship relationship) {
        Objects.requireNonNull(relationship, "relationship");
        ProductRelationshipKind opposite = switch (relationship.kind()) {
            case COMPATIBLE_WITH -> ProductRelationshipKind.INCOMPATIBLE_WITH;
            case INCOMPATIBLE_WITH -> ProductRelationshipKind.COMPATIBLE_WITH;
            default -> null;
        };
        if (opposite != null) {
            for (ProductIdentifier supplier : relationship.suppliers()) {
                if (related(opposite, relationship.client(), supplier)) {
                    throw new IllegalArgumentException("§7.20 " + relationship.client().identifier() + " and "
                            + supplier.identifier() + " can't be both compatible and incompatible");
                }
            }
        }
        relationships.add(relationship);
    }

    /**
     * Removes a relationship equal to {@code relationship}. It doesn't remove one supplier from a wider relationship,
     * nor an overlapping relationship that relates the same pair.
     *
     * @return false if no such relationship was kept
     */
    public boolean remove(ProductRelationship relationship) {
        return relationships.remove(Objects.requireNonNull(relationship, "relationship"));
    }

    /** Every relationship whose client is {@code client}, in the order they were added. */
    public List<ProductRelationship> relationshipsOf(ProductIdentifier client) {
        Objects.requireNonNull(client, "client");
        return relationships.stream().filter(r -> r.client().equals(client)).toList();
    }

    /** The suppliers of every {@code kind} relationship from {@code client}, merged. */
    public Set<ProductIdentifier> suppliersOf(ProductIdentifier client, ProductRelationshipKind kind) {
        Objects.requireNonNull(kind, "kind");
        Set<ProductIdentifier> suppliers = new LinkedHashSet<>();
        for (ProductRelationship relationship : relationshipsOf(client)) {
            if (relationship.kind() == kind) {
                suppliers.addAll(relationship.suppliers());
            }
        }
        return Collections.unmodifiableSet(suppliers);
    }

    /** What {@code client} can be up-sold to (§7.21). */
    public Set<ProductIdentifier> upgradesFor(ProductIdentifier client) {
        return suppliersOf(client, ProductRelationshipKind.UPGRADABLE_TO);
    }

    /** What can be cross-sold with {@code client} (§7.21). */
    public Set<ProductIdentifier> complementsFor(ProductIdentifier client) {
        return suppliersOf(client, ProductRelationshipKind.COMPLEMENTED_BY);
    }

    /** What an instance of {@code client} may be swapped for. */
    public Set<ProductIdentifier> substitutesFor(ProductIdentifier client) {
        return suppliersOf(client, ProductRelationshipKind.SUBSTITUTED_BY);
    }

    /** What replaces {@code client}, if it is obsolete. */
    public Set<ProductIdentifier> replacementsFor(ProductIdentifier client) {
        return suppliersOf(client, ProductRelationshipKind.REPLACED_BY);
    }

    /** Whether {@code client} is obsolete: something replaces it. */
    public boolean isReplaced(ProductIdentifier client) {
        return !replacementsFor(client).isEmpty();
    }

    /** Whether either product is recorded as compatible with the other. */
    public boolean areCompatible(ProductIdentifier a, ProductIdentifier b) {
        return related(ProductRelationshipKind.COMPATIBLE_WITH, a, b);
    }

    /** Whether either product is recorded as incompatible with the other. */
    public boolean areIncompatible(ProductIdentifier a, ProductIdentifier b) {
        return related(ProductRelationshipKind.INCOMPATIBLE_WITH, a, b);
    }

    private boolean related(ProductRelationshipKind kind, ProductIdentifier a, ProductIdentifier b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        return suppliersOf(a, kind).contains(b) || suppliersOf(b, kind).contains(a);
    }
}
