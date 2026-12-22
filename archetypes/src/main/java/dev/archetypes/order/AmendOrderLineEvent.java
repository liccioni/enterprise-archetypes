package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Changes, adds or deletes a line of an open order (§9.14, Table 9.12).
 *
 * <p>A target and a new line replace the target, the new line taking its place; a new line alone is added; a target
 * alone is deleted. The caller leaves {@code originalOrderLine} null: {@link Order#accept(OrderEvent)} records a copy
 * holding the line that was replaced or deleted.
 *
 * <p>Despatches, receipts and payments stay with the identifier they named. A replacement that keeps the target's
 * identifier keeps that history; one with a new identifier starts afresh, and a deleted line's history stays in the
 * trail but no longer counts. A new line may not take an identifier the trail already refers to.
 *
 * @param authorization who approved the change
 * @param reason nullable
 * @param target the line to replace or delete; nullable when adding
 * @param newOrderLine the replacement or added line; nullable when deleting
 * @param originalOrderLine the line replaced or deleted; null until accepted, and null for an addition
 * @param returnedItems items that go back because of the change, one per item
 */
public record AmendOrderLineEvent(
        Authorization authorization,
        String reason,
        OrderLineIdentifier target,
        OrderLine newOrderLine,
        OrderLine originalOrderLine,
        List<ReturnedItem> returnedItems)
        implements OrderEvent {

    public AmendOrderLineEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNullOrNonBlank(reason, "reason");
        returnedItems = List.copyOf(Objects.requireNonNull(returnedItems, "returnedItems"));
        if (target == null && newOrderLine == null) {
            throw new IllegalArgumentException("§9.14 an amendment needs a target line, a new line or both");
        }
    }

    AmendOrderLineEvent withOriginal(OrderLine original) {
        return new AmendOrderLineEvent(authorization, reason, target, newOrderLine, original, returnedItems);
    }

    AmendOrderLineEvent withReturned(List<ReturnedItem> more) {
        return new AmendOrderLineEvent(authorization, reason, target, newOrderLine, originalOrderLine,
                Stream.concat(returnedItems.stream(), more.stream()).toList());
    }
}
