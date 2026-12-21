package dev.archetypes.product;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * One actual product, such as the black sofa with aluminium legs delivered to a customer (§7.6).
 *
 * <p>An instance with a serial number has identity and equals any other version with that number; one without is a
 * plain value, whose features compare as a set, since each feature has one value whatever order they're listed in. An
 * agreed sale price is checked against the version of the type the instance holds, so an instance made
 * before a reprice can still be sold at the old price; take the current type from the catalog to avoid that.
 *
 * @param serialNumber nullable; not every product is numbered (§7.9)
 * @param type what kind of product it is
 * @param features one value for each mandatory feature of the type and at most one for each optional one (§7.10);
 *     null means none
 * @param salePrice what it was sold at; nullable until sold (§7.22)
 * @param batch the batch it came from; nullable, and of this instance's type when present (§7.9)
 */
public record ProductInstance(
        SerialNumber serialNumber, ProductType type, List<ProductFeatureInstance> features, SalePrice salePrice,
        Batch batch) {

    public ProductInstance {
        Objects.requireNonNull(type, "type");
        if (batch != null && !batch.batchOf().equals(type.id())) {
            throw new IllegalArgumentException("§7.9 batch " + batch.batchIdentifier().identifier() + " is of "
                    + batch.batchOf().identifier() + ", not " + type.id().identifier());
        }
        features = features == null ? List.of() : List.copyOf(features);
        requireFeaturesFit(type, features);
        if (salePrice != null) {
            requirePriceFits(type, salePrice);
        }
    }

    /** An instance that isn't from a tracked batch. */
    public ProductInstance(
            SerialNumber serialNumber, ProductType type, List<ProductFeatureInstance> features, SalePrice salePrice) {
        this(serialNumber, type, features, salePrice, null);
    }

    /** A copy of this instance sold at {@code price}. */
    public ProductInstance soldAt(SalePrice price) {
        Objects.requireNonNull(price, "price");
        return new ProductInstance(serialNumber, type, features, price, batch);
    }

    private static void requireFeaturesFit(ProductType type, List<ProductFeatureInstance> features) {
        Set<String> seen = new HashSet<>();
        for (ProductFeatureInstance feature : features) {
            if (!type.featureType(feature.name()).map(feature.type()::equals).orElse(false)) {
                throw new IllegalArgumentException("§7.10 product type " + type.id().identifier()
                        + " has no feature " + feature.name());
            }
            if (!seen.add(feature.name())) {
                throw new IllegalArgumentException("§7.10 feature " + feature.name() + " has more than one value");
            }
        }
        for (ProductFeatureType mandatory : type.mandatoryFeatures()) {
            if (!seen.contains(mandatory.name())) {
                throw new IllegalArgumentException("§7.10 feature " + mandatory.name() + " needs a value");
            }
        }
    }

    private static void requirePriceFits(ProductType type, SalePrice price) {
        switch (price) {
            case Price agreed when !type.prices().contains(agreed) -> throw new IllegalArgumentException(
                    "§7.22 product type " + type.id().identifier() + " doesn't offer that price");
            case ArbitraryPrice arbitrary when !arbitrary.amount().currency().equals(type.currency()) ->
                throw new IllegalArgumentException("§7.22 product type " + type.id().identifier() + " is priced in "
                        + type.currency().alphabeticCode());
            default -> {}
        }
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof ProductInstance that)) {
            return false;
        }
        if (serialNumber != null || that.serialNumber != null) {
            return Objects.equals(serialNumber, that.serialNumber);
        }
        return type.equals(that.type) && Set.copyOf(features).equals(Set.copyOf(that.features))
                && Objects.equals(salePrice, that.salePrice)
                && Objects.equals(batch, that.batch);
    }

    @Override
    public int hashCode() {
        return serialNumber != null ? serialNumber.hashCode() : Objects.hash(type, Set.copyOf(features), salePrice, batch);
    }
}
