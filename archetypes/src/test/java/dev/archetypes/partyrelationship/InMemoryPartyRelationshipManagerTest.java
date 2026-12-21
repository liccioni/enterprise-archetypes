package dev.archetypes.partyrelationship;

import static dev.archetypes.partyrelationship.Fixtures.EMPLOYEE;
import static dev.archetypes.partyrelationship.Fixtures.EMPLOYER;
import static dev.archetypes.partyrelationship.Fixtures.EMPLOYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InMemoryPartyRelationshipManagerTest {

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    private final PartyManager parties = new InMemoryPartyManager();
    private final PartyRelationshipManager relationships = new InMemoryPartyRelationshipManager(parties);

    @BeforeEach
    void registerParties() {
        parties.addParty(acme);
        parties.addParty(alice);
    }

    @Test
    @DisplayName("§5.5 Acme hires Alice")
    void acmeHiresAlice() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);

        PartyRelationship employment = relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT);

        assertThat(employer.party()).isEqualTo(acme.id());
        assertThat(employer.type()).isEqualTo(EMPLOYER);
        assertThat(relationships.findRole(employer.id())).contains(employer);
        assertThat(relationships.rolesOf(acme.id())).containsExactly(employer);
        assertThat(relationships.relationshipsOf(employer.id())).containsExactly(employment);
        assertThat(relationships.relationshipsOf(employee.id())).containsExactly(employment);
        assertThat(employment.client()).isEqualTo(employer.id());
        assertThat(employment.supplier()).isEqualTo(employee.id());
    }

    @Test
    @DisplayName("§5.7 an organization can't be an employee")
    void refusesARoleTheKindOfPartyCantPlay() {
        assertThatThrownBy(() -> relationships.assignRole(acme.id(), EMPLOYEE))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§5.7"))
                .hasMessageContaining("Acme Ltd is an organization and can't play Employee");
        assertThat(relationships.rolesOf(acme.id())).isEmpty();
        assertThatThrownBy(() -> relationships.assignRole(alice.id(), EMPLOYER))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Alice Smith is a person and can't play Employer");
    }

    @Test
    @DisplayName("§5.7 roles must fit the relationship type")
    void refusesRolesTheRelationshipTypeDoesntAllow() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);

        assertThatThrownBy(() -> relationships.formRelationship(employee.id(), employer.id(), EMPLOYMENT))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.section()).isEqualTo("§5.7"));
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();
    }

    @Test
    void refusesAnUnknownParty() {
        PartyIdentifier nobody = new PartyIdentifier("nobody");
        assertThatThrownBy(() -> relationships.assignRole(nobody, EMPLOYEE))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(relationships.rolesOf(nobody)).isEmpty();
    }

    @Test
    void refusesAnUnknownRole() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRoleIdentifier unknown = new PartyRoleIdentifier("unknown");

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), unknown, EMPLOYMENT))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> relationships.formRelationship(unknown, employer.id(), EMPLOYMENT))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();
    }

    @Test
    void refusesADuplicateRelationship() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT);

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relationships.relationshipsOf(employer.id())).hasSize(1);
    }

    @Test
    void aSecondTypeWithTheSameNameCantRedefineIt() {
        PartyRoleType looseEmployee = new PartyRoleType("Employee", null,
                Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
        relationships.assignRole(alice.id(), EMPLOYEE);

        assertThatThrownBy(() -> relationships.assignRole(acme.id(), looseEmployee))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relationships.rolesOf(acme.id())).isEmpty();

        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.rolesOf(alice.id()).getFirst();
        relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT);
        PartyRelationshipType reworded = new PartyRelationshipType("Employment", "reworded",
                EMPLOYMENT.constraints());

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), reworded))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relationships.relationshipsOf(employer.id())).hasSize(1);
    }

    @Test
    @DisplayName("§5.3 a role can't be related to itself")
    void refusesARoleRelatedToItself() {
        PartyRoleType sibling = new PartyRoleType("Sibling", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRelationshipType siblings = new PartyRelationshipType("Siblings", null,
                Set.of(new PartyRelationshipConstraint("Sibling", "Sibling")));
        PartyRole role = relationships.assignRole(alice.id(), sibling);

        assertThatThrownBy(() -> relationships.formRelationship(role.id(), role.id(), siblings))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relationships.relationshipsOf(role.id())).isEmpty();
    }

    @Test
    @DisplayName("§5.7 a role whose party is gone can't join a relationship")
    void refusesARoleWhosePartyWasDeleted() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        parties.deleteParty(alice.id());

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();
        assertThat(relationships.findPartyByPartyRoleIdentifier(employee.id())).isEmpty();
    }

    @Test
    void aPartyCanPlayManyRoles() {
        PartyRoleType customer = new PartyRoleType("Customer", null,
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)));

        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        PartyRole asCustomer = relationships.assignRole(alice.id(), customer);

        assertThat(relationships.rolesOf(alice.id())).containsExactly(employee, asCustomer);
    }

    @Test
    @DisplayName("§4.23 a party can be found from a role it plays")
    void findsThePartyPlayingARole() {
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);

        assertThat(relationships.findPartyByPartyRoleIdentifier(employee.id())).contains(alice);
        assertThat(relationships.findPartyByPartyRoleIdentifier(new PartyRoleIdentifier("unknown"))).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> new InMemoryPartyRelationshipManager(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.assignRole(alice.id(), null)).isInstanceOf(NullPointerException.class);
    }
}
