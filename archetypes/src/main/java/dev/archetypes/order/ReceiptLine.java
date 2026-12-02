package dev.archetypes.order;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * How many items of one order line a delivery brought, whether they've been checked, and which were rejected
 * (§9.19).
 *
 * @param line the order line
 * @param numberReceived at least 1
 * @param isAssessed whether the items have been checked
 * @param rejectedItems one per rejected item, no more than were received
 */
public record ReceiptLine(
        OrderLineIdentifier line, int numberReceived, boolean isAssessed, List<RejectedItem> rejectedItems) {

    public ReceiptLine {
        Objects.requireNonNull(line, "line");
        rejectedItems = List.copyOf(Objects.requireNonNull(rejectedItems, "rejectedItems"));
        if (numberReceived < 1) {
            throw new IllegalArgumentException("§9.19 numberReceived must be at least 1: " + numberReceived);
        }
        if (rejectedItems.size() > numberReceived) {
            throw new IllegalArgumentException("§9.19 more items rejected than received");
        }
    }

    /** The items received less those rejected. */
    public int numberAccepted() {
        return numberReceived - rejectedItems.size();
    }

    ReceiptLine withRejected(List<RejectedItem> more) {
        List<RejectedItem> all = new ArrayList<>(rejectedItems);
        all.addAll(more);
        return new ReceiptLine(line, numberReceived, isAssessed, all);
    }

    ReceiptLine assessed() {
        return new ReceiptLine(line, numberReceived, true, rejectedItems);
    }
}
