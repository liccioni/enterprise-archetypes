package dev.archetypes.order;

import dev.archetypes.common.Preconditions;

/**
 * One item the receiver rejected from a delivery (§9.18–9.19).
 *
 * @param reason nullable
 */
public record RejectedItem(String reason) {

    public RejectedItem {
        Preconditions.requireNullOrNonBlank(reason, "reason");
    }
}
