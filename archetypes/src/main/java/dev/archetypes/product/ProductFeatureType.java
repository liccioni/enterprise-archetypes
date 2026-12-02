package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.Objects;
import java.util.Set;

/**
 * A feature a product type may be made with, such as a colour, and the values it can take (§7.10).
 *
 * <p>The book types the values as {@code Object}; here they are strings, so a value can be checked against the list.
 *
 * @param name unique within a product type, e.g. {@code "upholstery colour"}
 * @param description nullable
 * @param possibleValues at least one non-blank value
 */
public record ProductFeatureType(String name, String description, Set<String> possibleValues) {

    public ProductFeatureType {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(possibleValues, "possibleValues");
        possibleValues.forEach(value -> Preconditions.requireNonBlank(value, "possibleValues"));
        possibleValues = Set.copyOf(possibleValues);
        if (possibleValues.isEmpty()) {
            throw new IllegalArgumentException("feature " + name + " needs at least one possible value");
        }
    }
}
