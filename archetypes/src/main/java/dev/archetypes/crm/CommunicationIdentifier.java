package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a communication (§6.5).
 *
 * @param identifier letters, digits and hyphens only
 */
public record CommunicationIdentifier(String identifier) implements UniqueIdentifier {

    public CommunicationIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static CommunicationIdentifier random() {
        return new CommunicationIdentifier(UUID.randomUUID().toString());
    }
}
