package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.Party;
import java.util.Objects;
import java.util.Set;

/**
 * A kind of role, such as Employee or Customer, shared by all roles of that kind (§5.6).
 *
 * <p>Role name and description live here rather than on each {@link PartyRole}, as the book recommends when types
 * are used.
 *
 * @param name e.g. {@code "Employee"}
 * @param description nullable
 * @param constraints which kinds of party may play the role; at least one (§5.7)
 */
public record PartyRoleType(String name, String description, Set<PartyRoleConstraint> constraints) {

    public PartyRoleType {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(constraints, "constraints");
        constraints = Set.copyOf(constraints);
        if (constraints.isEmpty()) {
            throw new IllegalArgumentException("constraints must allow at least one kind of party");
        }
    }

    /** Whether any of this type's constraints allows {@code party} to play the role (§5.7). */
    public boolean canPlayRole(Party party) {
        Objects.requireNonNull(party, "party");
        return constraints.stream().anyMatch(constraint -> constraint.canPlayRole(party));
    }
}
