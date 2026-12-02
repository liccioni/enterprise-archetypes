package dev.archetypes.order;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * How many items of one order line a despatch sent, and which the customer rejected (§9.18).
 *
 * @param line the order line
 * @param numberDespatched at least 1
 * @param rejectedItems one per rejected item, no more than were despatched
 */
public record DespatchLine(OrderLineIdentifier line, int numberDespatched, List<RejectedItem> rejectedItems) {

    public DespatchLine {
        Objects.requireNonNull(line, "line");
        rejectedItems = List.copyOf(Objects.requireNonNull(rejectedItems, "rejectedItems"));
        if (numberDespatched < 1) {
            throw new IllegalArgumentException("§9.18 numberDespatched must be at least 1: " + numberDespatched);
        }
        if (rejectedItems.size() > numberDespatched) {
            throw new IllegalArgumentException("§9.18 more items rejected than despatched");
        }
    }

    DespatchLine withRejected(List<RejectedItem> more) {
        List<RejectedItem> all = new ArrayList<>(rejectedItems);
        all.addAll(more);
        return new DespatchLine(line, numberDespatched, all);
    }
}
