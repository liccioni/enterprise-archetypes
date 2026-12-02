package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import dev.archetypes.money.Currency;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A kind of product the business sells, such as a sofa model (§7.6).
 *
 * <p>A type is data with identity: two versions with the same identifier are equal, so a repriced type replaces the
 * old one in a catalog. Its prices are held here as values rather than through a separate pricing association.
 *
 * @param id identifies the type (§7.8)
 * @param name needn't be unique
 * @param description nullable
 * @param mandatoryFeatures features every instance must have a value for; null means none
 * @param optionalFeatures features an instance may have a value for; null means none. Names are unique across both
 *     lists
 * @param prices at least one, all in one currency (§7.22)
 */
public record ProductType(
        ProductIdentifier id,
        String name,
        String description,
        List<ProductFeatureType> mandatoryFeatures,
        List<ProductFeatureType> optionalFeatures,
        List<Price> prices) {

    public ProductType {
        Objects.requireNonNull(id, "id");
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        mandatoryFeatures = mandatoryFeatures == null ? List.of() : List.copyOf(mandatoryFeatures);
        optionalFeatures = optionalFeatures == null ? List.of() : List.copyOf(optionalFeatures);
        Objects.requireNonNull(prices, "prices");
        prices.forEach(price -> Objects.requireNonNull(price, "prices"));
        prices = List.copyOf(prices);
        Set<String> names = new HashSet<>();
        for (ProductFeatureType feature : Stream.concat(mandatoryFeatures.stream(), optionalFeatures.stream()).toList()) {
            if (!names.add(feature.name())) {
                throw new IllegalArgumentException("§7.10 product type " + id.identifier()
                        + " has two features named " + feature.name());
            }
        }
        if (prices.isEmpty()) {
            throw new IllegalArgumentException("product type " + id.identifier() + " needs at least one price");
        }
        Currency currency = prices.getFirst().amount().currency();
        if (prices.stream().anyMatch(price -> !price.amount().currency().equals(currency))) {
            throw new IllegalArgumentException("product type " + id.identifier() + " has prices in more than one currency");
        }
    }

    /** The currency all this type's prices are in. */
    public Currency currency() {
        return prices.getFirst().amount().currency();
    }

    /**
     * The prices that apply at {@code at} in the situation {@code context}, cheapest first.
     *
     * @throws java.util.NoSuchElementException if a price's preconditions need a fact the context lacks
     */
    public List<Price> pricesFor(RuleContext context, Instant at) {
        List<Price> valid = new ArrayList<>();
        for (Price price : prices) {
            if (price.isValid(context, at)) {
                valid.add(price);
            }
        }
        valid.sort(Comparator.comparing(price -> price.amount().amount()));
        return List.copyOf(valid);
    }

    /** The mandatory or optional feature type called {@code name}. */
    public Optional<ProductFeatureType> featureType(String name) {
        Objects.requireNonNull(name, "name");
        return Stream.concat(mandatoryFeatures.stream(), optionalFeatures.stream())
                .filter(feature -> feature.name().equals(name))
                .findFirst();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ProductType that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
