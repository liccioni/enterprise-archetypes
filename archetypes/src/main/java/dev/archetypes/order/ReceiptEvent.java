package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Goods received against a purchase order (§9.19).
 *
 * @param authorization who approved the receipt
 * @param deliveryIdentifier unique among the order's receipts
 * @param date when the goods arrived
 * @param lines at least one, each for a different order line
 */
public record ReceiptEvent(
        Authorization authorization, String deliveryIdentifier, Instant date, List<ReceiptLine> lines)
        implements OrderEvent {

    public ReceiptEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNonBlank(deliveryIdentifier, "deliveryIdentifier");
        Objects.requireNonNull(date, "date");
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("§9.19 a receipt has at least one line");
        }
        Set<OrderLineIdentifier> seen = new HashSet<>();
        for (ReceiptLine line : lines) {
            if (!seen.add(line.line())) {
                throw new IllegalArgumentException("§9.19 order line received twice in one delivery: "
                        + line.line().identifier());
            }
        }
    }

    /** A copy with the line for {@code lineId} changed; NoSuchElementException if the receipt has none. */
    ReceiptEvent withLine(OrderLineIdentifier lineId, UnaryOperator<ReceiptLine> change) {
        ReceiptLine target = lines.stream().filter(line -> line.line().equals(lineId)).findFirst()
                .orElseThrow(() -> new NoSuchElementException(
                        "delivery " + deliveryIdentifier + " has no line " + lineId.identifier()));
        return new ReceiptEvent(authorization, deliveryIdentifier, date,
                lines.stream().map(line -> line == target ? change.apply(line) : line).toList());
    }
}
