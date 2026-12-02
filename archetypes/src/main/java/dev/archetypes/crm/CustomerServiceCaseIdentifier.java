package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a customer service case (Table 6.2).
 *
 * @param identifier letters, digits and hyphens only
 */
public record CustomerServiceCaseIdentifier(String identifier) implements UniqueIdentifier {

    public CustomerServiceCaseIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static CustomerServiceCaseIdentifier random() {
        return new CustomerServiceCaseIdentifier(UUID.randomUUID().toString());
    }
}
