package dev.archetypes.order;

import java.util.Objects;

/**
 * Closes an open order once it is complete (§9.12).
 *
 * @param authorization who approved closing it
 */
public record CloseEvent(Authorization authorization) implements OrderEvent {

    public CloseEvent {
        Objects.requireNonNull(authorization, "authorization");
    }
}
