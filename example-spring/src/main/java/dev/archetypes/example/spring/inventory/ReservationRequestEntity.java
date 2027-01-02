package dev.archetypes.example.spring.inventory;

import dev.archetypes.example.persistence.support.Columns;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A {@link dev.archetypes.inventory.ReservationRequest} that is waiting, or the current reservation made from it
 * (Phase 7v plan, Decision 5); a request whose reservation is fulfilled or cancelled, or that is withdrawn, is deleted. Never leaves
 * {@link JpaInventory}.
 */
@Entity
@Table(name = "reservation_request")
public class ReservationRequestEntity {

    enum Status {
        WAITING,
        RESERVED
    }

    @Id
    @Column(length = 100)
    String id;

    /** The order requests were made in, breaking ties between equal dates received on the waiting list. */
    @Column(nullable = false)
    long seq;

    @Column(nullable = false, length = 100)
    String productId;

    @Column(nullable = false, columnDefinition = Columns.INSTANT)
    Instant dateReceived;

    @Column(nullable = false)
    int numberRequested;

    /** {@code PartySummary} JSON. */
    @Lob
    @Column(nullable = false)
    String requester;

    /** A JSON array of {@code PartySummary}s. */
    @Lob
    @Column(nullable = false)
    String receivers;

    /** {@code RuleContext} JSON, or {@code null} for none. */
    @Lob
    String context;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    Status status;

    /** When the instances were reserved; {@code null} while waiting. */
    @Column(columnDefinition = Columns.INSTANT)
    Instant dateActioned;

    /** The order reservations were made in; {@code null} while waiting. */
    Long reservedSeq;

    /** The entry's cancellation policy when the reservation was made, as {@code RuleSet} JSON; nullable. */
    @Lob
    String cancellationPolicy;

    protected ReservationRequestEntity() {}

    ReservationRequestEntity(String id, String productId) {
        this.id = id;
        this.productId = productId;
    }
}
