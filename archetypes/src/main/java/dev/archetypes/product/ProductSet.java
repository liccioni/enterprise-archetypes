package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.Objects;
import java.util.Set;

/**
 * A named set of product types, by identifier, that a package's propositions of inclusion choose from (§7.17,
 * Figure 7.18), e.g. the starters on a set menu.
 *
 * @param name names the set within a package type
 * @param productReferences the product types in it; at least one
 */
public record ProductSet(String name, Set<ProductIdentifier> productReferences) {

    public ProductSet {
        Preconditions.requireNonBlank(name, "name");
        productReferences = Set.copyOf(Objects.requireNonNull(productReferences, "productReferences"));
        if (productReferences.isEmpty()) {
            throw new IllegalArgumentException("§7.17 product set " + name + " needs at least one product type");
        }
    }

    /** Whether {@code reference} is in this set. */
    public boolean contains(ProductIdentifier reference) {
        return productReferences.contains(Objects.requireNonNull(reference, "reference"));
    }

    /** The number of product types in this set, its cardinality |S| (§7.18). */
    public int size() {
        return productReferences.size();
    }
}
