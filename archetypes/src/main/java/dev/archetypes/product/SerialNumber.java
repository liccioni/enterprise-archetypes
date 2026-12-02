package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a product instance (§7.9).
 *
 * <p>Check digits aren't validated: the book lists the numbering schemes as sources, not as rules to enforce.
 *
 * @param identifier letters, digits, hyphens and dots only
 */
public record SerialNumber(String identifier) implements UniqueIdentifier {

    public SerialNumber {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9.-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits, hyphens and dots: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static SerialNumber random() {
        return new SerialNumber(UUID.randomUUID().toString());
    }
}
