package dev.archetypes.product;

import dev.archetypes.money.Money;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** A {@link ProductCatalog} held in memory. Not thread-safe. */
public final class InMemoryProductCatalog implements ProductCatalog {

    private final Map<ProductIdentifier, ProductType> types = new LinkedHashMap<>();
    private final Map<String, CatalogEntry> entries = new LinkedHashMap<>();

    @Override
    public CatalogEntry addProductType(ProductType type) {
        Objects.requireNonNull(type, "type");
        if (types.containsKey(type.id())) {
            types.put(type.id(), type);
            return entries.values().stream()
                    .filter(entry -> entry.products().contains(type.id()))
                    .findFirst()
                    .orElseThrow();
        }
        return addEntry(type.id().identifier(), null, Set.of(), type);
    }

    @Override
    public CatalogEntry addEntry(String catalogIdentifier, String description, Set<String> categories, ProductType first) {
        Objects.requireNonNull(first, "first");
        CatalogEntry entry = new CatalogEntry(catalogIdentifier, description, categories, List.of(first.id()));
        if (entries.containsKey(catalogIdentifier)) {
            throw new IllegalArgumentException("§7.12 the catalog already has an entry " + catalogIdentifier);
        }
        entries.put(catalogIdentifier, entry);
        types.put(first.id(), first);
        return entry;
    }

    @Override
    public CatalogEntry addProductType(String catalogIdentifier, ProductType type) {
        Objects.requireNonNull(type, "type");
        CatalogEntry entry = requireEntry(catalogIdentifier);
        if (!entry.products().contains(type.id())) {
            List<ProductIdentifier> products = new ArrayList<>(entry.products());
            products.add(type.id());
            entry = new CatalogEntry(entry.catalogIdentifier(), entry.description(), entry.categories(), products);
            entries.put(catalogIdentifier, entry);
        }
        types.put(type.id(), type);
        return entry;
    }

    @Override
    public void removeProductType(ProductIdentifier id) {
        Objects.requireNonNull(id, "id");
        if (types.remove(id) == null) {
            throw new NoSuchElementException("the catalog has no product type " + id.identifier());
        }
        Iterator<Map.Entry<String, CatalogEntry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, CatalogEntry> mapping = it.next();
            CatalogEntry entry = mapping.getValue();
            if (!entry.products().contains(id)) {
                continue;
            }
            List<ProductIdentifier> remaining = entry.products().stream().filter(p -> !p.equals(id)).toList();
            if (remaining.isEmpty()) {
                it.remove();
            } else {
                mapping.setValue(new CatalogEntry(
                        entry.catalogIdentifier(), entry.description(), entry.categories(), remaining));
            }
        }
    }

    @Override
    public List<ProductType> findProductTypeByCatalogIdentifier(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        return findEntry(catalogIdentifier).map(this::typesOf).orElse(List.of());
    }

    @Override
    public Optional<ProductType> findProductTypeByProductIdentifier(ProductIdentifier id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(types.get(id));
    }

    @Override
    public List<ProductType> findProductTypeByName(String name) {
        Objects.requireNonNull(name, "name");
        return types.values().stream().filter(type -> type.name().equalsIgnoreCase(name)).toList();
    }

    @Override
    public List<ProductType> findProductTypeByCategory(String category) {
        Objects.requireNonNull(category, "category");
        return entries.values().stream()
                .filter(entry -> entry.categories().contains(category))
                .flatMap(entry -> typesOf(entry).stream())
                .distinct()
                .toList();
    }

    @Override
    public List<ProductType> findProductTypeByProductFeatureType(Collection<ProductFeatureType> features) {
        Objects.requireNonNull(features, "features");
        return types.values().stream().filter(type -> type.offers(features)).toList();
    }

    @Override
    public List<ProductType> findProductTypeByProductFeatureTypeAndPrice(
            Collection<ProductFeatureType> features, Money minimum, Money maximum, Instant at) {
        Objects.requireNonNull(features, "features");
        PriceRange range = new PriceRange(minimum, maximum);
        Objects.requireNonNull(at, "at");
        return types.values().stream()
                .filter(type -> type.offers(features) && type.hasPriceIn(range, at))
                .toList();
    }

    @Override
    public Optional<CatalogEntry> findEntry(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        return Optional.ofNullable(entries.get(catalogIdentifier));
    }

    private CatalogEntry requireEntry(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        CatalogEntry entry = entries.get(catalogIdentifier);
        if (entry == null) {
            throw new NoSuchElementException("the catalog has no entry " + catalogIdentifier);
        }
        return entry;
    }

    private List<ProductType> typesOf(CatalogEntry entry) {
        return entry.products().stream().map(types::get).toList();
    }
}
