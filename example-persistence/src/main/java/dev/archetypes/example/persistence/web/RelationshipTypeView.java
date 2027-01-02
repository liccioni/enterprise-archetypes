package dev.archetypes.example.persistence.web;

import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import java.util.Comparator;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** A relationship type as the API shows it (§5.6–5.7); allowed pairs sorted by client, then supplier. */
record RelationshipTypeView(String name, String description, List<Allowed> allowed, JsonNode requirements) {

    record Allowed(String client, String supplier) {}

    static RelationshipTypeView of(PartyRelationshipType type) {
        return new RelationshipTypeView(type.name(), type.description(),
                type.constraints().stream()
                        .sorted(Comparator.comparing(PartyRelationshipConstraint::clientRoleTypeName)
                                .thenComparing(PartyRelationshipConstraint::supplierRoleTypeName))
                        .map(c -> new Allowed(c.clientRoleTypeName(), c.supplierRoleTypeName()))
                        .toList(),
                RoleTypeView.rules(type.requirementsForRelationship()));
    }
}
