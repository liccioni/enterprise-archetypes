package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a party (§4.6).
 *
 * @param identifier letters, digits and hyphens only
 */
public record PartyIdentifier(String identifier) implements UniqueIdentifier {

    public PartyIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static PartyIdentifier random() {
        return new PartyIdentifier(UUID.randomUUID().toString());
    }
}
