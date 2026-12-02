package dev.archetypes.product;

import java.util.Objects;

/**
 * The value a feature has on one product instance, e.g. black upholstery (§7.10).
 *
 * @param type the feature type; name and description live there
 * @param value one of the type's possible values
 */
public record ProductFeatureInstance(ProductFeatureType type, String value) {

    public ProductFeatureInstance {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        if (!type.possibleValues().contains(value)) {
            throw new IllegalArgumentException("§7.10 " + value + " is not a possible value of feature " + type.name());
        }
    }

    public String name() {
        return type.name();
    }

    /** Nullable. */
    public String description() {
        return type.description();
    }
}
