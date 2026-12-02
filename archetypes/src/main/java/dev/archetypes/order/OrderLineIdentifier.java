package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;

/**
 * Identifies an order line or charge line within its order (§9.5, §9.8).
 *
 * @param identifier letters, digits and hyphens only
 */
public record OrderLineIdentifier(String identifier) implements UniqueIdentifier {

    public OrderLineIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits and hyphens: " + identifier);
        }
    }

    /** The identifier for the {@code sequence}th line of an order; a sequence number is enough within one order. */
    public static OrderLineIdentifier of(int sequence) {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence must be positive: " + sequence);
        }
        return new OrderLineIdentifier(Integer.toString(sequence));
    }
}
