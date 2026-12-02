package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.Objects;

/**
 * One item sent back after a cancellation or amendment (§9.12, §9.14).
 *
 * @param line the order line the item was ordered on
 * @param reason nullable
 */
public record ReturnedItem(OrderLineIdentifier line, String reason) {

    public ReturnedItem {
        Objects.requireNonNull(line, "line");
        Preconditions.requireNullOrNonBlank(reason, "reason");
    }
}
