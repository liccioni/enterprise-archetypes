package dev.archetypes.example.persistence.partyrelationship;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The persistence shape of a {@link dev.archetypes.partyrelationship.PartyRelationshipConstraint}. */
@Embeddable
public class RelationshipConstraintEmbeddable {

    @Column(nullable = false, length = 200)
    String clientRoleTypeName;

    @Column(nullable = false, length = 200)
    String supplierRoleTypeName;

    protected RelationshipConstraintEmbeddable() {}

    RelationshipConstraintEmbeddable(String clientRoleTypeName, String supplierRoleTypeName) {
        this.clientRoleTypeName = clientRoleTypeName;
        this.supplierRoleTypeName = supplierRoleTypeName;
    }
}
