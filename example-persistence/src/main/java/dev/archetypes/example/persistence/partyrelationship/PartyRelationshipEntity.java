package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * The persistence shape of a {@link dev.archetypes.partyrelationship.PartyRelationship}. The library gives a
 * relationship no identity, so the key is the order it was formed in (Phase 7v plan, Decision 4); the two roles and the type name
 * are unique together. Never leaves {@link JpaPartyRelationshipManager}.
 */
@Entity
@Table(name = "party_relationship")
public class PartyRelationshipEntity {

    @Id
    long seq;

    @Column(nullable = false, length = 100)
    String clientRoleId;

    @Column(nullable = false, length = 100)
    String supplierRoleId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "relationship_type_name", nullable = false)
    PartyRelationshipTypeEntity type;

    protected PartyRelationshipEntity() {}

    PartyRelationshipEntity(long seq, String clientRoleId, String supplierRoleId, PartyRelationshipTypeEntity type) {
        this.seq = seq;
        this.clientRoleId = clientRoleId;
        this.supplierRoleId = supplierRoleId;
        this.type = type;
    }
}
