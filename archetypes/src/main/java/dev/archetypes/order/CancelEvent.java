package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.List;
import java.util.Objects;

/**
 * Cancels an open order (§9.12).
 *
 * @param authorization who approved cancelling it
 * @param reason nullable
 * @param returnedItems items that go back because of the cancellation, one per item
 */
public record CancelEvent(Authorization authorization, String reason, List<ReturnedItem> returnedItems)
        implements OrderEvent {

    public CancelEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        returnedItems = List.copyOf(Objects.requireNonNull(returnedItems, "returnedItems"));
    }
}
