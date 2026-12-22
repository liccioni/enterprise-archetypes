package dev.archetypes.example.spring.inventory;

import dev.archetypes.example.spring.inventory.ReservationRequestEntity.Status;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Waiting requests and current reservations; used only by {@link JpaInventory}. */
interface ReservationRequestRepository extends JpaRepository<ReservationRequestEntity, String> {

    @Query("select coalesce(max(r.seq), 0) from ReservationRequestEntity r")
    long lastSeq();

    @Query("select coalesce(max(r.reservedSeq), 0) from ReservationRequestEntity r")
    long lastReservedSeq();

    boolean existsByStatusAndProductId(Status status, String productId);

    /** The waiting list, in the order it is served. */
    List<ReservationRequestEntity> findByStatusOrderByDateReceivedAscSeqAsc(Status status);

    Optional<ReservationRequestEntity> findFirstByStatusAndProductIdOrderByDateReceivedAscSeqAsc(
            Status status, String productId);

    /** Current reservations, in the order they were made. */
    List<ReservationRequestEntity> findByStatusOrderByReservedSeq(Status status);
}
