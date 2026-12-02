package dev.archetypes.inventory;

import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A party's request to reserve some instances of one product type (§8.9, Table 8.6).
 *
 * @param id identifies the request and the reservation made from it
 * @param product the product type wanted
 * @param dateReceived when the request arrived; the waiting list is served in this order
 * @param numberRequested at least 1; the request is met in full or not at all
 * @param requester who asked
 * @param receivers at least one party the instances are for; may include the requester
 * @param context the facts the entry's availability policy is checked against (§8.8); nullable, meaning none
 */
public record ReservationRequest(
        ReservationIdentifier id,
        ProductIdentifier product,
        Instant dateReceived,
        int numberRequested,
        PartySummary requester,
        List<PartySummary> receivers,
        RuleContext context) {

    public ReservationRequest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(product, "product");
        Objects.requireNonNull(dateReceived, "dateReceived");
        Objects.requireNonNull(requester, "requester");
        Objects.requireNonNull(receivers, "receivers");
        receivers.forEach(receiver -> Objects.requireNonNull(receiver, "receivers"));
        receivers = List.copyOf(receivers);
        if (numberRequested < 1) {
            throw new IllegalArgumentException("numberRequested must be at least 1: " + numberRequested);
        }
        if (receivers.isEmpty()) {
            throw new IllegalArgumentException("reservation request " + id.identifier() + " needs a receiver");
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ReservationRequest that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
