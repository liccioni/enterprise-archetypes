package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.UUID;

/**
 * Uniquely identifies a {@link Batch} (§7.9), e.g. the batch number printed on a label.
 *
 * @param identifier letters, digits, hyphens and dots only
 */
public record BatchIdentifier(String identifier) implements UniqueIdentifier {

    public BatchIdentifier {
        Preconditions.requireNonBlank(identifier, "identifier");
        if (!identifier.matches("[A-Za-z0-9.-]+")) {
            throw new IllegalArgumentException("identifier must be letters, digits, hyphens and dots: " + identifier);
        }
    }

    /** A new identifier based on a random UUID. */
    public static BatchIdentifier random() {
        return new BatchIdentifier(UUID.randomUUID().toString());
    }
}
