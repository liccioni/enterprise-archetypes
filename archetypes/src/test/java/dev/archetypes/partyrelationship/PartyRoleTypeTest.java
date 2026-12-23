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

    private static final Set<PartyRoleConstraint> PERSONS = Set.of(new PartyRoleConstraint(PartyKind.PERSON));
    private static final Responsibility TIMESHEETS = new Responsibility("Keep timesheets", null,
            ResponsibilityTest.rules("on time", "timesheetsLate = 0"), null);
    private static final Responsibility REVIEWS = new Responsibility("Review juniors", null,
            ResponsibilityTest.rules("enough reviews", "reviewsDone >= 4"),
            ResponsibilityTest.rules("senior", "seniority >= 3"));

    private static PartyRoleType employee(Set<Responsibility> mandatory, Set<Responsibility> optional) {
        return new PartyRoleType("Employee", null, PERSONS, null, mandatory, optional);
    }

    @Test
    @DisplayName("§5.8 a role type finds its mandatory and optional responsibilities by name")
    void findsResponsibilities() {
        PartyRoleType type = employee(Set.of(TIMESHEETS), Set.of(REVIEWS));

        assertThat(type.findResponsibility("Review juniors")).contains(REVIEWS);
        assertThat(type.findResponsibility("Keep timesheets")).contains(TIMESHEETS);
        assertThat(type.findResponsibility("Fly planes")).isEmpty();
        assertThat(type.isMandatory("Keep timesheets")).isTrue();
        assertThat(type.isMandatory("Review juniors")).isFalse();
    }

    @Test
    void responsibilitiesAreCopied() {
        Set<Responsibility> mandatory = new HashSet<>(Set.of(TIMESHEETS));
        PartyRoleType type = employee(mandatory, Set.of());
        mandatory.add(REVIEWS);

        assertThat(type.mandatoryResponsibilities()).containsExactly(TIMESHEETS);
    }

    @Test
    @DisplayName("§5.8 a responsibility is mandatory or optional, not both")
    void notBothMandatoryAndOptional() {
        assertThatThrownBy(() -> employee(Set.of(TIMESHEETS), Set.of(TIMESHEETS)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Keep timesheets");
    }

    @Test
    void responsibilityNamesAreUnique() {
        Responsibility otherTimesheets = new Responsibility("Keep timesheets", "monthly");

        assertThatThrownBy(() -> employee(Set.of(TIMESHEETS, otherTimesheets), Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Keep timesheets");
        assertThatThrownBy(() -> employee(Set.of(TIMESHEETS), Set.of(otherTimesheets)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Keep timesheets");
    }

    @Test
    void responsibilitySetsAreRequired() {
        assertThatThrownBy(() -> employee(null, Set.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> employee(Set.of(), null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void theShorterConstructorsHaveNoResponsibilities() {
        assertThat(EMPLOYEE.mandatoryResponsibilities()).isEmpty();
        assertThat(EMPLOYEE.optionalResponsibilities()).isEmpty();
    }

    @Test
    @DisplayName("role types that differ in one responsibility's rules are different")
    void equalityComparesResponsibilities() {
        Responsibility laxTimesheets = new Responsibility("Keep timesheets", null,
                ResponsibilityTest.rules("on time", "timesheetsLate <= 1"), null);

        assertThat(employee(Set.of(TIMESHEETS), Set.of())).isNotEqualTo(employee(Set.of(laxTimesheets), Set.of()));
        assertThat(employee(Set.of(TIMESHEETS), Set.of())).isEqualTo(employee(Set.of(TIMESHEETS), Set.of()));
    }
}
