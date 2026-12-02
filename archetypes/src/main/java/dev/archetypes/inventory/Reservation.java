package dev.archetypes.inventory;

import dev.archetypes.product.SerialNumber;
import dev.archetypes.rule.RuleSet;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Product instances held for a request's receivers (§8.9).
 *
 * <p>The book links a reservation to its instances; here it holds their serial numbers, since the instances stay in
 * the inventory.
 *
 * @param request what was asked for
 * @param dateActioned when the instances were reserved; not before the request was received
 * @param instances exactly {@code request.numberRequested()} distinct serial numbers
 * @param cancellationPolicy the entry's cancellation policy when the reservation was made; nullable, meaning it may
 *     always be cancelled
 */
public record Reservation(
        ReservationRequest request, Instant dateActioned, List<SerialNumber> instances, RuleSet cancellationPolicy) {

    public Reservation {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(dateActioned, "dateActioned");
        Objects.requireNonNull(instances, "instances");
        instances.forEach(serial -> Objects.requireNonNull(serial, "instances"));
        instances = List.copyOf(instances);
        if (dateActioned.isBefore(request.dateReceived())) {
            throw new IllegalArgumentException("reservation " + request.id().identifier()
                    + " can't be actioned before its request was received");
        }
        if (instances.size() != request.numberRequested()) {
            throw new IllegalArgumentException("reservation " + request.id().identifier() + " needs "
                    + request.numberRequested() + " instances but has " + instances.size());
        }
        if (new HashSet<>(instances).size() != instances.size()) {
            throw new IllegalArgumentException("reservation " + request.id().identifier() + " holds an instance twice");
        }
    }

    /** The identifier of the request the reservation was made from. */
    public ReservationIdentifier id() {
        return request.id();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Reservation that && id().equals(that.id());
    }

    @Override
    public int hashCode() {
        return id().hashCode();
    }
}
