package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * How a catalog presents one or more product types, such as generic aspirin made by several firms (§7.12).
 *
 * <p>Holds the types' identifiers, not the types: the catalog keeps the current version of each.
 *
 * @param catalogIdentifier unique within its catalog
 * @param description nullable
 * @param categories what the entry is filed under; null means none
 * @param products at least one, without repeats; kept in the order added
 */
public record CatalogEntry(
        String catalogIdentifier, String description, Set<String> categories, List<ProductIdentifier> products) {

    public CatalogEntry {
        Preconditions.requireNonBlank(catalogIdentifier, "catalogIdentifier");
        Preconditions.requireNullOrNonBlank(description, "description");
        if (categories == null) {
            categories = Set.of();
        }
        categories.forEach(category -> Preconditions.requireNonBlank(category, "categories"));
        categories = Set.copyOf(categories);
        Objects.requireNonNull(products, "products");
        products = List.copyOf(products);
        if (products.isEmpty()) {
            throw new IllegalArgumentException("catalog entry " + catalogIdentifier + " needs at least one product");
        }
        if (new HashSet<>(products).size() != products.size()) {
            throw new IllegalArgumentException("catalog entry " + catalogIdentifier + " lists a product twice");
        }
    }
}
