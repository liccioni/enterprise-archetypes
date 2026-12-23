package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.Party;
import dev.archetypes.rule.RuleSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A kind of role, such as Employee or Customer, shared by all roles of that kind (§5.6).
 *
 * <p>Role name and description live here rather than on each {@link PartyRole}, as the book recommends when types
 * are used.
 *
 * @param name e.g. {@code "Employee"}
 * @param description nullable
 * @param constraints which kinds of party may play the role; at least one (§5.7)
 * @param requirementsForRole rules a party must also meet to play the role, e.g. being an adult (§5.7); null means
 *     none
 * @param mandatoryResponsibilities responsibilities every role of this type assumes when it is assigned (§5.8)
 * @param optionalResponsibilities responsibilities a role of this type may be given later (§5.8); no name is in
 *     both sets, and names are unique
 */
public record PartyRoleType(
        String name,
        String description,
        Set<PartyRoleConstraint> constraints,
        RuleSet requirementsForRole,
        Set<Responsibility> mandatoryResponsibilities,
        Set<Responsibility> optionalResponsibilities) {

    public PartyRoleType {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(constraints, "constraints");
        constraints = Set.copyOf(constraints);
        if (constraints.isEmpty()) {
            throw new IllegalArgumentException("constraints must allow at least one kind of party");
        }
        mandatoryResponsibilities = Set.copyOf(Objects.requireNonNull(mandatoryResponsibilities,
                "mandatoryResponsibilities"));
        optionalResponsibilities = Set.copyOf(Objects.requireNonNull(optionalResponsibilities,
                "optionalResponsibilities"));
        Set<String> names = new HashSet<>();
        Stream.concat(mandatoryResponsibilities.stream(), optionalResponsibilities.stream()).forEach(r -> {
            if (!names.add(r.name())) {
                throw new IllegalArgumentException("role type " + name + " has responsibility " + r.name()
                        + " more than once");
            }
        });
    }

    /** A role type with requirements but no responsibilities. */
    public PartyRoleType(
            String name, String description, Set<PartyRoleConstraint> constraints, RuleSet requirementsForRole) {
        this(name, description, constraints, requirementsForRole, Set.of(), Set.of());
    }

    /** A role type with no requirements beyond its constraints. */
    public PartyRoleType(String name, String description, Set<PartyRoleConstraint> constraints) {
        this(name, description, constraints, null);
    }

    /** The mandatory or optional responsibility with this name, if this type defines one (§5.8). */
    public Optional<Responsibility> findResponsibility(String responsibilityName) {
        return Stream.concat(mandatoryResponsibilities.stream(), optionalResponsibilities.stream())
                .filter(r -> r.name().equals(responsibilityName))
                .findFirst();
    }

    /** Whether this type's mandatory responsibilities include one with this name (§5.8). */
    public boolean isMandatory(String responsibilityName) {
        return mandatoryResponsibilities.stream().anyMatch(r -> r.name().equals(responsibilityName));
    }

    /** Whether any of this type's constraints allows {@code party} to play the role (§5.7). */
    public boolean canPlayRole(Party party) {
        Objects.requireNonNull(party, "party");
        return constraints.stream().anyMatch(constraint -> constraint.canPlayRole(party));
    }
}
