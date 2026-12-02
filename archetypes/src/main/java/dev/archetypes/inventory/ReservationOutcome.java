package dev.archetypes.inventory;

import java.util.Objects;

/**
 * What became of a reservation request (§8.9).
 *
 * <p>The book's makeReservation returns a reservation and leaves waiting implicit; here the outcome says which.
 */
public sealed interface ReservationOutcome permits ReservationOutcome.Reserved, ReservationOutcome.WaitListed {

    /** The request was met at once. */
    record Reserved(Reservation reservation) implements ReservationOutcome {

        public Reserved {
            Objects.requireNonNull(reservation, "reservation");
        }
    }

    /** The request couldn't be met yet and is on the waiting list. */
    record WaitListed(ReservationRequest request) implements ReservationOutcome {

        public WaitListed {
            Objects.requireNonNull(request, "request");
        }
    }
}
