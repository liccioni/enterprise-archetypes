package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import java.util.Objects;
import java.util.Set;

/**
 * A kind of relationship, such as Employment, shared by all relationships of that kind (§5.6).
 *
 * @param name e.g. {@code "Employment"}
 * @param description nullable
 * @param constraints which pairs of role types may form the relationship; at least one (§5.7)
 */
public record PartyRelationshipType(String name, String description, Set<PartyRelationshipConstraint> constraints) {

    public PartyRelationshipType {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(constraints, "constraints");
        constraints = Set.copyOf(constraints);
        if (constraints.isEmpty()) {
            throw new IllegalArgumentException("constraints must allow at least one pair of role types");
        }
    }

    /** Whether any of this type's constraints allows this client and supplier role type (§5.7). */
    public boolean canFormRelationship(PartyRoleType client, PartyRoleType supplier) {
        Objects.requireNonNull(client, "client");
        Objects.requireNonNull(supplier, "supplier");
        return constraints.stream().anyMatch(constraint -> constraint.canFormRelationship(client, supplier));
    }
}
