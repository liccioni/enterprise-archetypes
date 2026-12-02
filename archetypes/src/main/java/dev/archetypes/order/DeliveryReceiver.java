package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.partyrelationship.PartySummary;
import java.util.Objects;

/**
 * The party that receives the goods for an order or one of its lines (§9.7).
 *
 * <p>The book makes DeliveryReceiver a kind of PartySummary; records can't extend one another, so it wraps one.
 *
 * @param summary who receives the goods, and where
 * @param deliveryInstructions nullable
 */
public record DeliveryReceiver(PartySummary summary, String deliveryInstructions) {

    public DeliveryReceiver {
        Objects.requireNonNull(summary, "summary");
        Preconditions.requireNullOrNonBlank(deliveryInstructions, "deliveryInstructions");
    }
}
