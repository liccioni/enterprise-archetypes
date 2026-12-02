package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies an order (§9.3).
 *
 * @param identifier letters, digits and hyphens only
 */
public record OrderIdentifier(String identifier) implements UniqueIdentifier {

    public OrderIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static OrderIdentifier random() {
        return new OrderIdentifier(UUID.randomUUID().toString());
    }
}
