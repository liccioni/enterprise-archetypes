package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a product (§7.8; e.g. a GTIN, an ISBN or a stock code).
 *
 * <p>Check digits aren't validated: the book lists the numbering schemes as sources, not as rules to enforce.
 *
 * @param identifier letters, digits, hyphens and dots only
 */
public record ProductIdentifier(String identifier) implements UniqueIdentifier {

    public ProductIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9.-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits, hyphens and dots: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static ProductIdentifier random() {
        return new ProductIdentifier(UUID.randomUUID().toString());
    }
}
