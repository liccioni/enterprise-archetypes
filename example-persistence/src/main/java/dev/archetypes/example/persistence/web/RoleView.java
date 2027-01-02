package dev.archetypes.example.persistence.web;

import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import java.util.List;

/** A role a party plays, with its responsibilities (§5.8) and the relationships it is in (§5.3), as the API shows it. */
record RoleView(
        String id,
        String party,
        String type,
        List<AssignedResponsibilityView> responsibilities,
        List<RelationshipView> relationships) {

    /** A relationship between two roles, by role identifier and type name. */
    record RelationshipView(String client, String supplier, String type) {

        static RelationshipView of(PartyRelationship relationship) {
            return new RelationshipView(relationship.client().identifier(), relationship.supplier().identifier(),
                    relationship.type().name());
        }
    }

    static RoleView of(PartyRole role, PartyRelationshipManager manager) {
        return new RoleView(role.id().identifier(), role.party().identifier(), role.type().name(),
                manager.responsibilitiesOf(role.id()).stream().map(AssignedResponsibilityView::of).toList(),
                manager.relationshipsOf(role.id()).stream().map(RelationshipView::of).toList());
    }
}
