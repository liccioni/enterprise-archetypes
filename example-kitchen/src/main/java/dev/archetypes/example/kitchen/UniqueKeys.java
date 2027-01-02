package dev.archetypes.example.kitchen;

import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Tells a unique-key violation from other integrity failures, so only the one the caller means becomes a
 * {@link KitchenConflictException}. Anything else (a value too long for its column, a missing party) is rethrown
 * unchanged.
 */
final class UniqueKeys {

    private UniqueKeys() {}

    /** The conflict {@code conflict} makes if {@code e} broke the unique key {@code constraint}; otherwise {@code e}. */
    static RuntimeException conflictIf(DataIntegrityViolationException e, String constraint,
            Supplier<KitchenConflictException> conflict) {
        String name = constraint.toLowerCase(Locale.ROOT);
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(name)) {
                return conflict.get();
            }
        }
        return e;
    }
}
