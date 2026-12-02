package dev.archetypes.inventory;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a reservation request, and the reservation made from it (§8.9).
 *
 * @param identifier letters, digits and hyphens only
 */
public record ReservationIdentifier(String identifier) implements UniqueIdentifier {

    public ReservationIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static ReservationIdentifier random() {
        return new ReservationIdentifier(UUID.randomUUID().toString());
    }
}
