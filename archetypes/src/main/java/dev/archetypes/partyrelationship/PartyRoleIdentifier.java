package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a party role (§5.3).
 *
 * @param identifier letters, digits and hyphens only
 */
public record PartyRoleIdentifier(String identifier) implements UniqueIdentifier {

    public PartyRoleIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static PartyRoleIdentifier random() {
        return new PartyRoleIdentifier(UUID.randomUUID().toString());
    }
}
