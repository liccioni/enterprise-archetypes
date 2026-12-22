package dev.archetypes.product;

import java.util.Objects;
import java.util.Set;

/**
 * A fixed relationship between product types that isn't packaging or containment (§7.20, Figure 7.19), e.g. a
 * small coffee upgradable to a large one.
 *
 * <p>Product types are named by identifier, not held as values, so a relationship survives a product type being
 * re-priced. The relationship is directed from the client to its suppliers.
 *
 * @param kind what the relationship means
 * @param client the product type it is about
 * @param suppliers the product types it relates the client to; at least one, never the client itself
 */
public record ProductRelationship(ProductRelationshipKind kind, ProductIdentifier client,
        Set<ProductIdentifier> suppliers) {

    public ProductRelationship {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(client, "client");
        suppliers = Set.copyOf(Objects.requireNonNull(suppliers, "suppliers"));
        if (suppliers.isEmpty()) {
            throw new IllegalArgumentException("§7.20 a product relationship has at least one supplier");
        }
        if (suppliers.contains(client)) {
            throw new IllegalArgumentException(
                    "§7.20 product type " + client.identifier() + " can't be related to itself");
        }
    }
}
