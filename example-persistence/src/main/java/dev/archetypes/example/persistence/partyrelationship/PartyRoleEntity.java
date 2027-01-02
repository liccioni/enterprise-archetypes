package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * The persistence shape of a {@link dev.archetypes.partyrelationship.PartyRole}, keyed by its identifier. It refers
 * to its party by identifier only, with no foreign key: a role outlives its party's deletion (Phase 7v plan, Decision 3). Never
 * leaves {@link JpaPartyRelationshipManager}.
 */
@Entity
@Table(name = "party_role")
public class PartyRoleEntity {

    @Id
    @Column(length = 100)
    String id;

    /** The order roles were assigned in, so {@code rolesOf} lists them as the in-memory manager does. */
    @Column(nullable = false)
    long seq;

    @Column(nullable = false, length = 100)
    String partyId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "role_type_name", nullable = false)
    PartyRoleTypeEntity type;

    protected PartyRoleEntity() {}

    PartyRoleEntity(String id, String partyId, PartyRoleTypeEntity type) {
        this.id = id;
        this.partyId = partyId;
        this.type = type;
    }
}
