package dev.archetypes.example.spring.crm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The identifier of a communication once recorded in a case, kept so it is never used again in any case (§6.5;
 * Phase 7v part 2 plan, Decision 2).
 */
@Entity
@Table(name = "used_communication_identifier")
public class UsedCommunicationIdentifierEntity {

    @Id
    @Column(length = 100)
    String id;

    protected UsedCommunicationIdentifierEntity() {}

    UsedCommunicationIdentifierEntity(String id) {
        this.id = id;
    }
}
