package dev.archetypes.partyrelationship;

import java.util.Objects;

/**
 * A relationship between two party roles, one on the client side and one on the supplier side (§5.3). Only binary
 * relationships are modelled; the book reduces n-ary ones to several binary ones (§5.4).
 *
 * <p>The book gives a relationship no identifier, so here it is a value: the same two roles can hold a given
 * relationship type only once.
 *
 * @param client the client-side role
 * @param supplier the supplier-side role; never the same as {@code client}
 * @param type what kind of relationship it is
 */
public record PartyRelationship(PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type) {

    public PartyRelationship {
        Objects.requireNonNull(client, "client");
        Objects.requireNonNull(supplier, "supplier");
        Objects.requireNonNull(type, "type");
        if (client.equals(supplier)) {
            throw new IllegalArgumentException("a relationship needs two different roles: " + client.identifier());
        }
    }

    /** Whether {@code role} is on either side of this relationship. */
    public boolean involves(PartyRoleIdentifier role) {
        Objects.requireNonNull(role, "role");
        return client.equals(role) || supplier.equals(role);
    }
}
