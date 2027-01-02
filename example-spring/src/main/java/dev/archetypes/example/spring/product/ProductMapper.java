package dev.archetypes.example.spring.product;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.support.Amounts;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.money.Money;
import dev.archetypes.product.CatalogEntry;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.util.Objects;
import java.util.Set;

/** Maps product types and catalog entries to their entities and back. Pure functions; no Spring. */
public final class ProductMapper {

    private ProductMapper() {}

    /**
     * A new entity holding every field of {@code type}; its {@code seq} is left for the catalog to set.
     *
     * @throws java.util.NoSuchElementException if a price is in a currency {@code currencies} doesn't know
     */
    public static ProductTypeEntity toEntity(ProductType type, CurrencyRegistry currencies) {
        Objects.requireNonNull(type, "type");
        ProductTypeEntity entity = new ProductTypeEntity(type.id().identifier(), type.name(), type.description());
        type.mandatoryFeatures().forEach(feature -> entity.mandatoryFeatures.add(toEmbeddable(feature)));
        type.optionalFeatures().forEach(feature -> entity.optionalFeatures.add(toEmbeddable(feature)));
        type.prices().forEach(price -> entity.prices.add(toEmbeddable(price, currencies)));
        return entity;
    }

    public static ProductType toProductType(ProductTypeEntity entity, CurrencyRegistry currencies) {
        Objects.requireNonNull(entity, "entity");
        return new ProductType(new ProductIdentifier(entity.id), entity.name, entity.description,
                entity.mandatoryFeatures.stream().map(ProductMapper::toFeature).toList(),
                entity.optionalFeatures.stream().map(ProductMapper::toFeature).toList(),
                entity.prices.stream().map(price -> toPrice(price, currencies)).toList());
    }

    /** A new entity holding every field of {@code entry}; its {@code seq} is left for the catalog to set. */
    public static CatalogEntryEntity toEntity(CatalogEntry entry) {
        Objects.requireNonNull(entry, "entry");
        CatalogEntryEntity entity = new CatalogEntryEntity(entry.catalogIdentifier(), entry.description());
        entity.categories.addAll(entry.categories());
        entry.products().forEach(product -> entity.products.add(product.identifier()));
        return entity;
    }

    public static CatalogEntry toCatalogEntry(CatalogEntryEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new CatalogEntry(entity.catalogIdentifier, entity.description, Set.copyOf(entity.categories),
                entity.products.stream().map(ProductIdentifier::new).toList());
    }

    private static FeatureEmbeddable toEmbeddable(ProductFeatureType feature) {
        return new FeatureEmbeddable(feature.name(), feature.description(),
                feature.possibleValues().stream().sorted().toList());
    }

    private static ProductFeatureType toFeature(FeatureEmbeddable feature) {
        return new ProductFeatureType(feature.name, feature.description, Set.copyOf(feature.possibleValues));
    }

    private static PriceEmbeddable toEmbeddable(Price price, CurrencyRegistry currencies) {
        return new PriceEmbeddable(Amounts.toColumn(price.amount().amount()),
                currencies.codeOf(price.amount().currency()), price.validity().validFrom(),
                price.validity().validTo(),
                price.preconditions() == null ? null : RuleSetJson.toJson(price.preconditions()));
    }

    private static Price toPrice(PriceEmbeddable price, CurrencyRegistry currencies) {
        return new Price(new Money(Amounts.fromColumn(price.amount), currencies.currency(price.currencyCode)),
                new ValidityPeriod(price.validFrom, price.validTo),
                price.preconditions == null ? null : RuleSetJson.fromJson(price.preconditions));
    }
}
