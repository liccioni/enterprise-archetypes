package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartyRoleTypeTest {

    private static final Person ALICE = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));
    private static final Organization ACME =
            Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));

    private static final PartyRoleType EMPLOYEE =
            new PartyRoleType("Employee", "works for an employer", Set.of(new PartyRoleConstraint(PartyKind.PERSON)));

    @Test
    @DisplayName("§5.7 only allowed kinds of party can play a role")
    void onlyAllowedKindsCanPlay() {
        assertThat(EMPLOYEE.canPlayRole(ALICE)).isTrue();
        assertThat(EMPLOYEE.canPlayRole(ACME)).isFalse();
    }

    @Test
    @DisplayName("§5.7 any of a role type's constraints can allow a party")
    void anyConstraintAllows() {
        PartyRoleType customer = new PartyRoleType("Customer", null,
                Set.of(new PartyRoleConstraint(PartyKind.PERSON), new PartyRoleConstraint(PartyKind.ORGANIZATION)));

        assertThat(customer.canPlayRole(ALICE)).isTrue();
        assertThat(customer.canPlayRole(ACME)).isTrue();
    }

    @Test
    @DisplayName("§5.6 a role type allows at least one kind of party")
    void needsAConstraint() {
        assertThatThrownBy(() -> new PartyRoleType("Employee", null, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§5.6 a role type has a name")
    void needsAName() {
        Set<PartyRoleConstraint> persons = Set.of(new PartyRoleConstraint(PartyKind.PERSON));
        assertThatThrownBy(() -> new PartyRoleType(null, null, persons))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("name");
        assertThatThrownBy(() -> new PartyRoleType(" ", null, persons)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constraintNeedsAKind() {
        assertThatThrownBy(() -> new PartyRoleConstraint(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("typeOfParty");
    }

    @Test
    void constraintsAreCopied() {
        Set<PartyRoleConstraint> constraints = new HashSet<>(Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRoleType employee = new PartyRoleType("Employee", null, constraints);

        constraints.add(new PartyRoleConstraint(PartyKind.ORGANIZATION));

        assertThat(employee.canPlayRole(ACME)).isFalse();
    }

    @Test
    void partyRoleIdentifierFollowsPartyIdentifierFormat() {
        assertThatThrownBy(() -> new PartyRoleIdentifier("role#1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PartyRoleIdentifier(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(PartyRoleIdentifier.random()).isNotEqualTo(PartyRoleIdentifier.random());
    }
}
