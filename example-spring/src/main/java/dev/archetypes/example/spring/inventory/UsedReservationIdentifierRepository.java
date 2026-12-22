package dev.archetypes.example.spring.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

/** Reservation request identifiers ever accepted; used only by {@link JpaInventory}. */
interface UsedReservationIdentifierRepository extends JpaRepository<UsedReservationIdentifierEntity, String> {}
