package dev.archetypes.order;

import java.util.Objects;

/**
 * Opens an assembled order (§9.12).
 *
 * @param authorization who approved opening it
 */
public record OpenEvent(Authorization authorization) implements OrderEvent {

    public OpenEvent {
        Objects.requireNonNull(authorization, "authorization");
    }
}
