package dev.archetypes.example.spring.web;

import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import java.util.List;
import java.util.stream.Collectors;

/** A relationship type to define (§5.6–5.7): which role types may be its client and supplier, and its rules. */
record NewRelationshipType(String name, String description, List<Allowed> allowed, NewProduct.NewRule requirements) {

    /** A role type pair the relationship may connect, by role type name. */
    record Allowed(String client, String supplier) {}

    PartyRelationshipType toRelationshipType() {
        Requests.required(name, "name");
        return new PartyRelationshipType(name, description,
                Requests.required(allowed, "allowed").stream()
                        .map(pair -> new PartyRelationshipConstraint(Requests.required(pair.client(), "allowed.client"),
                                Requests.required(pair.supplier(), "allowed.supplier")))
                        .collect(Collectors.toSet()),
                Requests.ruleSet(requirements, "requirements"));
    }
}
