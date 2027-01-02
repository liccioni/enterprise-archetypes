package dev.archetypes.example.persistence.partyrelationship;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.ADULT_EMPLOYEE;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.CONTRACTOR;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.EMPLOYEE;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.EMPLOYER;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.EMPLOYMENT;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.PARTNERSHIP;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.SIGNED_EMPLOYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.example.persistence.party.JpaPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleOverride;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * The cases of the library's {@code InMemoryPartyRelationshipManagerTest} and {@code RequirementsTest}, against the
 * database, plus round trips.
 */
@DataJpaTest
@Import({JpaPartyManager.class, JpaPartyRelationshipManager.class})
class JpaPartyRelationshipManagerTest {

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager relationships;

    @Autowired
    JpaPartyRelationshipManager jpaRelationships;

    @Autowired
    TestEntityManager entityManager;

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    @BeforeEach
    void registerParties() {
        parties.addParty(acme);
        parties.addParty(alice);
        flushAndClear();
    }

    /** Writes everything to the database and forgets it, so the next read comes from the tables. */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static RuleContext aged(int age) {
        return RuleContext.named("hiring")
                .withVariable("age", BigDecimal.valueOf(age))
                .withVariable("minimumAge", BigDecimal.valueOf(18));
    }

    @Test
    void everyFieldSurvivesTheDatabase() {
        PartyRole client = relationships.assignRole(acme.id(), CONTRACTOR, aged(40));
        PartyRole supplier = relationships.assignRole(alice.id(), CONTRACTOR, aged(30));
        PartyRoleType employerOfContractors = new PartyRoleType("Employer", null,
                Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
        PartyRole employer = relationships.assignRole(acme.id(), employerOfContractors);
        PartyRelationshipType contracting = new PartyRelationshipType("Contracting", "work done under contract",
                Set.of(new PartyRelationshipConstraint("Employer", "Contractor"),
                        new PartyRelationshipConstraint("Contractor", "Contractor")),
                PARTNERSHIP.requirementsForRelationship());
        RuleContext signed = RuleContext.named("signing").withProposition("contractSigned", true);
        PartyRelationship first = relationships.formRelationship(employer.id(), supplier.id(), contracting, signed);
        PartyRelationship second = relationships.formRelationship(client.id(), supplier.id(), contracting, signed);
        flushAndClear();

        PartyRole back = relationships.findRole(client.id()).orElseThrow();
        assertThat(back).isEqualTo(client);
        assertSameFields(back, client);
        assertSameFields(relationships.rolesOf(acme.id()), List.of(client, employer));
        assertSameFields(relationships.relationshipsOf(supplier.id()), List.of(first, second));
        assertThat(relationships.relationshipsOf(supplier.id())).containsExactly(first, second);
    }

    @Test
    void rolesOfTypeListsInAssignmentOrder() {
        Person bob = Person.of(new PartyIdentifier("bob"), PersonName.of("Bob", "Jones"));
        parties.addParty(bob);
        PartyRole first = relationships.assignRole(alice.id(), EMPLOYEE);
        relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole second = relationships.assignRole(bob.id(), EMPLOYEE);
        flushAndClear();

        assertThat(jpaRelationships.rolesOfType("Employee")).containsExactly(first, second);
    }

    @Test
    void rolesOfAnUnknownTypeIsEmpty() {
        relationships.assignRole(alice.id(), EMPLOYEE);
        flushAndClear();

        assertThat(jpaRelationships.rolesOfType("Astronaut")).isEmpty();
    }

    @Test
    @DisplayName("§5.5 Acme hires Alice")
    void acmeHiresAlice() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        flushAndClear();

        PartyRelationship employment = relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT);
        flushAndClear();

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
        flushAndClear();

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
        flushAndClear();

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
        flushAndClear();

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relationships.relationshipsOf(employer.id())).hasSize(1);
    }

    @Test
    @DisplayName("relationships are directed: (A, B) and (B, A) of a symmetric type are two")
    void bothDirectionsOfASymmetricTypeAreRecorded() {
        PartyRoleType sibling = new PartyRoleType("Sibling", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRelationshipType siblings = new PartyRelationshipType("Siblings", null,
                Set.of(new PartyRelationshipConstraint("Sibling", "Sibling")));
        Person bob = Person.of(new PartyIdentifier("bob"), PersonName.of("Bob", "Smith"));
        parties.addParty(bob);
        PartyRole a = relationships.assignRole(alice.id(), sibling);
        PartyRole b = relationships.assignRole(bob.id(), sibling);

        PartyRelationship ab = relationships.formRelationship(a.id(), b.id(), siblings);
        PartyRelationship ba = relationships.formRelationship(b.id(), a.id(), siblings);
        flushAndClear();

        assertThat(relationships.relationshipsOf(a.id())).containsExactly(ab, ba);
    }

    @Test
    void aSecondTypeWithTheSameNameCantRedefineIt() {
        PartyRoleType looseEmployee = new PartyRoleType("Employee", null,
                Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
        relationships.assignRole(alice.id(), EMPLOYEE);
        flushAndClear();

        assertThatThrownBy(() -> relationships.assignRole(acme.id(), looseEmployee))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a different role type named Employee is already in use");
        assertThat(relationships.rolesOf(acme.id())).isEmpty();

        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.rolesOf(alice.id()).getFirst();
        relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT);
        flushAndClear();
        PartyRelationshipType reworded = new PartyRelationshipType("Employment", "reworded",
                EMPLOYMENT.constraints());

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), reworded))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a different relationship type named Employment is already in use");
        assertThat(relationships.relationshipsOf(employer.id())).hasSize(1);
    }

    @Test
    @DisplayName("§5.3 a role can't be related to itself")
    void refusesARoleRelatedToItself() {
        PartyRoleType sibling = new PartyRoleType("Sibling", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRelationshipType siblings = new PartyRelationshipType("Siblings", null,
                Set.of(new PartyRelationshipConstraint("Sibling", "Sibling")));
        PartyRole role = relationships.assignRole(alice.id(), sibling);
        flushAndClear();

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
        flushAndClear();

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("supplier");
        assertThatThrownBy(() -> relationships.formRelationship(employee.id(), employer.id(), EMPLOYMENT))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("client");
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();
        assertThat(relationships.findRole(employee.id())).contains(employee);
        assertThat(relationships.findPartyByPartyRoleIdentifier(employee.id())).isEmpty();
    }

    @Test
    void aPartyCanPlayManyRoles() {
        PartyRoleType customer = new PartyRoleType("Customer", null,
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)));

        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        PartyRole asCustomer = relationships.assignRole(alice.id(), customer);
        flushAndClear();

        assertThat(relationships.rolesOf(alice.id())).containsExactly(employee, asCustomer);
    }

    @Test
    @DisplayName("§4.23 a party can be found from a role it plays")
    void findsThePartyPlayingARole() {
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        flushAndClear();

        assertThat(relationships.findPartyByPartyRoleIdentifier(employee.id())).contains(alice);
        assertThat(relationships.findPartyByPartyRoleIdentifier(new PartyRoleIdentifier("unknown"))).isEmpty();
        assertThat(relationships.findRole(new PartyRoleIdentifier("unknown"))).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> relationships.assignRole(alice.id(), null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.assignRole(null, EMPLOYEE)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.assignRole(alice.id(), EMPLOYEE, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.formRelationship(null, null, EMPLOYMENT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.formRelationship(null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.formRelationship(null, null, EMPLOYMENT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.findRole(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.rolesOf(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> relationships.relationshipsOf(null)).isInstanceOf(NullPointerException.class);
    }

    // ---- requirements (RequirementsTest) ----

    @Test
    @DisplayName("§5.7 a role can require more than the kind of party")
    void roleRequirements() {
        PartyRole role = relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(30));
        flushAndClear();
        assertThat(relationships.rolesOf(alice.id())).containsExactly(role);

        assertThatThrownBy(() -> relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(16)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Employee")
                .hasMessageContaining("adult")
                .extracting(e -> ((RuleViolationException) e).section())
                .isEqualTo("§5.7");
        assertThat(relationships.rolesOf(alice.id())).containsExactly(role);
    }

    @Test
    @DisplayName("§5.7 the kind of party is checked before the requirements")
    void kindCheckedFirst() {
        assertThatThrownBy(() -> relationships.assignRole(acme.id(), ADULT_EMPLOYEE))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("organization");
    }

    @Test
    @DisplayName("§12.16 a role with requirements can't be assigned without its facts")
    void missingFacts() {
        assertThatThrownBy(() -> relationships.assignRole(alice.id(), ADULT_EMPLOYEE))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("age");
        assertThat(relationships.rolesOf(alice.id())).isEmpty();
    }

    @Test
    @DisplayName("§12.20 an override in the context lets a requirement be waived")
    void overrideWaivesRequirement() {
        Instant when = Instant.parse("2026-11-19T10:00:00Z");
        RuleOverride workExperience = new RuleOverride("isAdult", true, "work experience placement", when,
                new PartySignature(acme.id(), when, null, null), List.of());

        PartyRole role =
                relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(16).withRuleOverride(workExperience));
        flushAndClear();

        assertThat(relationships.rolesOf(alice.id())).containsExactly(role);
    }

    @Test
    @DisplayName("§5.7 a relationship can require more than the role pair")
    void relationshipRequirements() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(30));
        flushAndClear();

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), SIGNED_EMPLOYMENT,
                        RuleContext.named("hiring").withProposition("contractSigned", false)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Employment")
                .hasMessageContaining("signed");
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();

        PartyRelationship employment = relationships.formRelationship(employer.id(), employee.id(),
                SIGNED_EMPLOYMENT, RuleContext.named("hiring").withProposition("contractSigned", true));
        flushAndClear();
        assertThat(relationships.relationshipsOf(employer.id())).containsExactly(employment);
        assertSameFields(relationships.relationshipsOf(employee.id()).getFirst().type(), SIGNED_EMPLOYMENT);
    }

    @Test
    void theFullOverloadsCheckThePartiesThemselves() {
        RuleContext none = RuleContext.named("none");
        assertThatThrownBy(() -> jpaRelationships.assignRole(new PartyIdentifier("nobody"), EMPLOYEE, none))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("no party nobody");

        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), EMPLOYEE);
        parties.deleteParty(alice.id());
        flushAndClear();

        assertThatThrownBy(() -> jpaRelationships.formRelationship(employer.id(), employee.id(), EMPLOYMENT, none))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("the supplier role's party alice no longer exists");
    }
}
