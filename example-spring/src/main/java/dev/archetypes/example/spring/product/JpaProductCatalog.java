package dev.archetypes.example.spring.product;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.product.CatalogEntry;
import dev.archetypes.product.PriceRange;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * A {@link ProductCatalog} backed by JPA. It behaves as {@code InMemoryProductCatalog} does (Decision 6): the same
 * exceptions for the same misuse, types and entries listed in the order they were first added, and re-adding a type
 * replacing its stored version. *
 * <p>Known gaps against the in-memory manager: name matching runs in SQL, so it can differ from Java's
 * {@code equalsIgnoreCase} for a few Unicode names (final sigma, dotted capital I, ß); and insertion order comes from a
 * {@code seq} column read and incremented without locking, so like the in-memory manager it assumes one writer. The
 * feature and price finders load every type and filter in Java, with the same {@code ProductType} rules the in-memory
 * manager uses, rather than in SQL.
 */
@Component
@Transactional
public class JpaProductCatalog implements ProductCatalog {

    private final ProductTypeRepository types;
    private final CatalogEntryRepository entries;
    private final CurrencyRegistry currencies;

    JpaProductCatalog(ProductTypeRepository types, CatalogEntryRepository entries, CurrencyRegistry currencies) {
        this.types = types;
        this.entries = entries;
        this.currencies = currencies;
    }

    @Override
    public CatalogEntry addProductType(ProductType type) {
        Objects.requireNonNull(type, "type");
        if (types.existsById(type.id().identifier())) {
            store(type);
            return ProductMapper.toCatalogEntry(entries.findByProduct(type.id().identifier()).getFirst());
        }
        return addEntry(type.id().identifier(), null, Set.of(), type);
    }

    @Override
    public CatalogEntry addEntry(String catalogIdentifier, String description, Set<String> categories,
            ProductType first) {
        Objects.requireNonNull(first, "first");
        CatalogEntry entry = new CatalogEntry(catalogIdentifier, description, categories, List.of(first.id()));
        if (entries.existsById(catalogIdentifier)) {
            throw new IllegalArgumentException("§7.12 the catalog already has an entry " + catalogIdentifier);
        }
        CatalogEntryEntity entity = ProductMapper.toEntity(entry);
        entity.seq = entries.lastSeq() + 1;
        entries.save(entity);
        store(first);
        return entry;
    }

    @Override
    public CatalogEntry addProductType(String catalogIdentifier, ProductType type) {
        Objects.requireNonNull(type, "type");
        CatalogEntryEntity entry = requireEntry(catalogIdentifier);
        if (!entry.products.contains(type.id().identifier())) {
            entry.products.add(type.id().identifier());
        }
        store(type);
        return ProductMapper.toCatalogEntry(entry);
    }

    @Override
    public void removeProductType(ProductIdentifier id) {
        Objects.requireNonNull(id, "id");
        ProductTypeEntity stored = types.findById(id.identifier())
                .orElseThrow(() -> new NoSuchElementException("the catalog has no product type " + id.identifier()));
        types.delete(stored);
        for (CatalogEntryEntity entry : entries.findByProduct(id.identifier())) {
            entry.products.remove(id.identifier());
            if (entry.products.isEmpty()) {
                entries.delete(entry);
            }
        }
    }

    /** Every product type, in the order they were added. */
    @Transactional(readOnly = true)
    public List<ProductType> allProductTypes() {
        return allTypes().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> findProductTypeByCatalogIdentifier(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        return entries.findById(catalogIdentifier).map(entry -> typesOf(entry.products)).orElse(List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductType> findProductTypeByProductIdentifier(ProductIdentifier id) {
        Objects.requireNonNull(id, "id");
        return types.findById(id.identifier()).map(this::toProductType);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> findProductTypeByName(String name) {
        Objects.requireNonNull(name, "name");
        return types.findByNameIgnoreCaseOrderBySeq(name).stream().map(this::toProductType).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> findProductTypeByCategory(String category) {
        Objects.requireNonNull(category, "category");
        return typesOf(entries.findByCategory(category).stream()
                .flatMap(entry -> entry.products.stream())
                .distinct()
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> findProductTypeByProductFeatureType(Collection<ProductFeatureType> features) {
        Objects.requireNonNull(features, "features");
        return allTypes().filter(type -> type.offers(features)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductType> findProductTypeByProductFeatureTypeAndPrice(
            Collection<ProductFeatureType> features, Money minimum, Money maximum, Instant at) {
        Objects.requireNonNull(features, "features");
        PriceRange range = new PriceRange(minimum, maximum);
        Objects.requireNonNull(at, "at");
        return allTypes().filter(type -> type.offers(features) && type.hasPriceIn(range, at)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CatalogEntry> findEntry(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        return entries.findById(catalogIdentifier).map(ProductMapper::toCatalogEntry);
    }

    /** Saves {@code type}, replacing the stored version if there is one but keeping its place in the order. */
    private void store(ProductType type) {
        ProductTypeEntity entity = ProductMapper.toEntity(type, currencies);
        entity.seq = types.findById(entity.id).map(stored -> stored.seq).orElseGet(() -> types.lastSeq() + 1);
        types.save(entity);
    }

    private CatalogEntryEntity requireEntry(String catalogIdentifier) {
        Objects.requireNonNull(catalogIdentifier, "catalogIdentifier");
        return entries.findById(catalogIdentifier)
                .orElseThrow(() -> new NoSuchElementException("the catalog has no entry " + catalogIdentifier));
    }

    private List<ProductType> typesOf(List<String> productIds) {
        return productIds.stream()
                .map(id -> types.findById(id).orElseThrow())
                .map(this::toProductType)
                .toList();
    }

    private Stream<ProductType> allTypes() {
        return types.findAllByOrderBySeq().stream().map(this::toProductType);
    }

    private ProductType toProductType(ProductTypeEntity entity) {
        return ProductMapper.toProductType(entity, currencies);
    }
}
