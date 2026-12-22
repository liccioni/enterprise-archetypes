package dev.archetypes.example.spring.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The identifier of a reservation request once accepted, kept so it is never used again (§8.9). */
@Entity
@Table(name = "used_reservation_identifier")
public class UsedReservationIdentifierEntity {

    @Id
    @Column(length = 100)
    String id;

    protected UsedReservationIdentifierEntity() {}

    UsedReservationIdentifierEntity(String id) {
        this.id = id;
    }
}
