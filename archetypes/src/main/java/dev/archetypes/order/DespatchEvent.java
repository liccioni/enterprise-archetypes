package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.HashSet;
import java.util.NoSuchElementException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Goods sent out against a sales order (§9.18).
 *
 * @param authorization who approved the despatch
 * @param despatchIdentifier unique among the order's despatches
 * @param date when the goods were sent
 * @param shippingInstructions nullable
 * @param lines at least one, each for a different order line
 */
public record DespatchEvent(
        Authorization authorization,
        String despatchIdentifier,
        Instant date,
        String shippingInstructions,
        List<DespatchLine> lines)
        implements OrderEvent {

    public DespatchEvent {
        Objects.requireNonNull(authorization, "authorization");
        Preconditions.requireNonBlank(despatchIdentifier, "despatchIdentifier");
        Objects.requireNonNull(date, "date");
        Preconditions.requireNullOrNonBlank(shippingInstructions, "shippingInstructions");
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("§9.18 a despatch has at least one line");
        }
        Set<OrderLineIdentifier> seen = new HashSet<>();
        for (DespatchLine line : lines) {
            if (!seen.add(line.line())) {
                throw new IllegalArgumentException("§9.18 order line despatched twice in one despatch: "
                        + line.line().identifier());
            }
        }
    }

    /** A copy with the line for {@code lineId} changed; NoSuchElementException if the despatch has none. */
    DespatchEvent withLine(OrderLineIdentifier lineId, UnaryOperator<DespatchLine> change) {
        DespatchLine target = lines.stream().filter(line -> line.line().equals(lineId)).findFirst()
                .orElseThrow(() -> new NoSuchElementException(
                        "despatch " + despatchIdentifier + " has no line " + lineId.identifier()));
        return new DespatchEvent(authorization, despatchIdentifier, date, shippingInstructions,
                lines.stream().map(line -> line == target ? change.apply(line) : line).toList());
    }
}
