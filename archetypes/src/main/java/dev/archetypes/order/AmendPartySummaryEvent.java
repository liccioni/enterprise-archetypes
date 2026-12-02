package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.partyrelationship.PartySummary;
import java.util.Objects;

/**
 * Replaces, adds or deletes the party playing a role in an open order (§9.15, Table 9.13).
 *
 * <p>The receiver roles take a {@link DeliveryReceiver}, the others a plain {@link PartySummary}; with neither, the
 * role's party is deleted. The caller leaves the {@code original...} components null:
 * {@link Order#accept(OrderEvent)} records a copy holding what was replaced or deleted.
 *
 * @param authorization who approved the change
 * @param reason nullable
 * @param role the role amended
 * @param line the line whose receiver is amended; set only for ORDER_LINE_RECEIVER, and required for it
 * @param newSummary the new party for a non-receiver role; nullable
 * @param newReceiver the new receiver for a receiver role; nullable
 * @param originalSummary the party replaced or deleted from a non-receiver role; null until accepted
 * @param originalReceiver the receiver replaced or deleted; null until accepted
 */
public record AmendPartySummaryEvent(
        Authorization authorization,
        String reason,
        PartySummaryRoleInOrder role,
        OrderLineIdentifier line,
        PartySummary newSummary,
        DeliveryReceiver newReceiver,
        PartySummary originalSummary,
        DeliveryReceiver originalReceiver)
        implements OrderEvent {

    public AmendPartySummaryEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        Objects.requireNonNull(role, "role");
        if ((role == PartySummaryRoleInOrder.ORDER_LINE_RECEIVER) != (line != null)) {
            throw new IllegalArgumentException("§9.15 a line is named exactly when the role is ORDER_LINE_RECEIVER");
        }
        if (role.isReceiver() && (newSummary != null || originalSummary != null)) {
            throw new IllegalArgumentException("§9.15 " + role + " takes a DeliveryReceiver, not a PartySummary");
        }
        if (!role.isReceiver() && (newReceiver != null || originalReceiver != null)) {
            throw new IllegalArgumentException("§9.15 " + role + " takes a PartySummary, not a DeliveryReceiver");
        }
    }

    AmendPartySummaryEvent withOriginal(PartySummary summary, DeliveryReceiver receiver) {
        return new AmendPartySummaryEvent(authorization, reason, role, line, newSummary, newReceiver, summary,
                receiver);
    }
}
