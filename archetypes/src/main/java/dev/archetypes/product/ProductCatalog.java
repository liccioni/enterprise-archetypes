package dev.archetypes.product;

import dev.archetypes.money.Money;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The product types a business offers, filed in catalog entries (§7.11, Tables 7.5–7.6).
 *
 * <p>Finders return results in insertion order: of types for the name finder, of entries (then of types within each)
 * for the category finder, and of types for the feature and price finders. The book's ordering by quality of match
 * needs a fuzzy search this library doesn't have: the feature and price finders return only full matches.
 */
public interface ProductCatalog {

    /**
     * Adds {@code type} in an entry of its own, keyed by its product identifier (§7.12). If a type with that identifier
     * is already in the catalog, the new version replaces it and its entries are unchanged.
     *
     * @return the entry holding the type
     * @throws IllegalArgumentException if the type is new and another entry already has that catalog identifier
     */
    CatalogEntry addProductType(ProductType type);

    /**
     * Adds a new entry holding {@code first}, and records it as the type's current version.
     *
     * @throws IllegalArgumentException if an entry with {@code catalogIdentifier} exists
     */
    CatalogEntry addEntry(String catalogIdentifier, String description, Set<String> categories, ProductType first);

    /**
     * Adds {@code type} to the existing entry {@code catalogIdentifier}, and records it as the type's current version.
     *
     * @throws java.util.NoSuchElementException if there is no such entry
     */
    CatalogEntry addProductType(String catalogIdentifier, ProductType type);

    /**
     * Removes the type from the catalog and from every entry, removing any entry it leaves empty.
     *
     * @throws java.util.NoSuchElementException if the catalog has no such type
     */
    void removeProductType(ProductIdentifier id);

    List<ProductType> findProductTypeByCatalogIdentifier(String catalogIdentifier);

    Optional<ProductType> findProductTypeByProductIdentifier(ProductIdentifier id);

    /** Types whose name matches {@code name}, ignoring case. */
    List<ProductType> findProductTypeByName(String name);

    /** Types in any entry filed under {@code category}. */
    List<ProductType> findProductTypeByCategory(String category);

    /**
     * Types that can be had with every one of {@code features} (§7.11), as {@link ProductType#offers} decides: each
     * wanted feature lists the values the customer would accept, and two with the same name are both required. No
     * features means every type.
     */
    List<ProductType> findProductTypeByProductFeatureType(Collection<ProductFeatureType> features);

    /**
     * Types that can be had with every one of {@code features} and have a price valid at {@code at} between
     * {@code minimum} and {@code maximum}, both inclusive (§7.11), as {@link ProductType#hasPriceIn} decides. Features
     * match as in {@link #findProductTypeByProductFeatureType}. Price
     * preconditions are not evaluated; types priced in another currency are left out.
     *
     * @throws IllegalArgumentException if the ends are in different currencies or minimum exceeds maximum
     */
    List<ProductType> findProductTypeByProductFeatureTypeAndPrice(
            Collection<ProductFeatureType> features, Money minimum, Money maximum, Instant at);

    Optional<CatalogEntry> findEntry(String catalogIdentifier);
}
