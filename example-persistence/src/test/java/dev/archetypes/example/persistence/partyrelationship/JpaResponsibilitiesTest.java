package dev.archetypes.example.persistence.partyrelationship;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.EMPLOYER;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.EMPLOYMENT;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.RESPONSIBLE_EMPLOYEE;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.REVIEWS;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.TIMESHEETS;
import static dev.archetypes.example.persistence.partyrelationship.RelationshipFixtures.rules;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.party.JpaPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.AssignedResponsibility;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.MissingFactException;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** The library's {@code ResponsibilitiesTest} cases (§5.8–5.9) against the database, plus round trips. */
@DataJpaTest
@Import({JpaPartyManager.class, JpaPartyRelationshipManager.class})
class JpaResponsibilitiesTest {

    private static final Instant T = Instant.parse("2026-12-23T09:00:00Z");

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    @BeforeEach
    void registerParties() {
        parties.addParty(acme);
        parties.addParty(alice);
        flushAndClear();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private int rows(String table) {
        entityManager.flush();
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private static RuleContext facts(String name, int value) {
        return RuleContext.named("facts").withVariable(name, BigDecimal.valueOf(value));
    }

    private void capabilities(int age, int seniority) {
        manager.recordCapabilities(new Capabilities(alice.id(), RuleContext.named("alice")
                .withVariable("age", BigDecimal.valueOf(age))
                .withVariable("seniority", BigDecimal.valueOf(seniority))));
        flushAndClear();
    }

    private PartyRole employAlice() {
        capabilities(34, 5);
        PartyRole role = manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE);
        flushAndClear();
        return role;
    }

    @Test
    @DisplayName("a role type's responsibilities survive the database")
    void aRoleTypeWithResponsibilitiesSurvives() {
        manager.defineRoleType(RESPONSIBLE_EMPLOYEE);
        manager.defineRelationshipType(EMPLOYMENT);
        flushAndClear();

        PartyRoleType back = manager.findRoleType("Employee").orElseThrow();
        assertThat(back).isEqualTo(RESPONSIBLE_EMPLOYEE);
        assertSameFields(back, RESPONSIBLE_EMPLOYEE);
        assertThat(manager.findRelationshipType("Employment")).contains(EMPLOYMENT);
        assertThat(manager.findRoleType("Pilot")).isEmpty();
        assertThat(manager.findRelationshipType("Marriage")).isEmpty();
        assertThat(manager.defineRoleType(RESPONSIBLE_EMPLOYEE)).isEqualTo(RESPONSIBLE_EMPLOYEE);
        assertThat(manager.defineRelationshipType(EMPLOYMENT)).isEqualTo(EMPLOYMENT);
    }

    @Test
    @DisplayName("§5.8 a role type redefined with a changed responsibility is refused, after a fresh read")
    void redefiningWithAChangedResponsibilityIsRefused() {
        manager.defineRoleType(RESPONSIBLE_EMPLOYEE);
        manager.defineRelationshipType(EMPLOYMENT);
        flushAndClear();
        PartyRoleType laxer = new PartyRoleType("Employee", "works for an employer",
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)), rules("adult", "age >= 18"),
                Set.of(new Responsibility("Keep timesheets", "every Friday", rules("on time", "timesheetsLate <= 2"),
                        null)),
                Set.of(REVIEWS));

        assertThatThrownBy(() -> manager.defineRoleType(laxer)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manager.assignRole(alice.id(), laxer, facts("age", 30)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manager.defineRelationshipType(new PartyRelationshipType("Employment", "other",
                Set.of(new PartyRelationshipConstraint("Employer", "Employee")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§5.8 a role comes with its type's mandatory responsibilities")
    void aRoleComesWithItsMandatoryResponsibilities() {
        PartyRole role = employAlice();

        assertThat(manager.responsibilitiesOf(role.id())).singleElement().satisfies(assigned -> {
            assertThat(assigned.responsibility()).isEqualTo(TIMESHEETS);
            assertThat(assigned.mandatory()).isTrue();
            assertThat(assigned.period()).isEqualTo(ValidityPeriod.ALWAYS);
            assertThat(assigned.assignedBy()).isNull();
            assertThat(assigned.role()).isEqualTo(role.id());
        });
        assertThat(rows("assigned_responsibility")).isEqualTo(1);
    }

    @Test
    @DisplayName("§5.9 a party whose capabilities don't meet the role's requirements gets no role")
    void anUnderAgePartyGetsNoRole() {
        capabilities(16, 5);

        assertThatThrownBy(() -> manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.7");
        assertThat(manager.rolesOf(alice.id())).isEmpty();
    }

    @Test
    void noRecordedAgeMeansTheRequirementCantBeChecked() {
        assertThatThrownBy(() -> manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE))
                .isInstanceOf(MissingFactException.class);
    }

    @Test
    @DisplayName("§5.8 a mandatory responsibility whose requirements fail leaves no role and no rows")
    void aFailingMandatoryRequirementLeavesNoRole() {
        capabilities(34, 5);
        Responsibility leadership = new Responsibility("Lead the team", null, null, rules("veteran", "seniority >= 10"));
        PartyRoleType lead = new PartyRoleType("Team leader", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)),
                null, Set.of(leadership), Set.of());

        assertThatThrownBy(() -> manager.assignRole(alice.id(), lead))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8");
        assertThat(rows("party_role")).isZero();
        assertThat(rows("assigned_responsibility")).isZero();
    }

    @Test
    @DisplayName("§5.8 an optional responsibility survives the database with its period and signature")
    void anOptionalResponsibilitySurvives() {
        PartyRole role = employAlice();
        PartySignature byAcme = new PartySignature(acme.id(), T, "annual review", null);

        AssignedResponsibility assigned =
                manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.between(T, T.plusSeconds(60)),
                        byAcme);
        flushAndClear();

        assertThat(manager.responsibilitiesOf(role.id())).extracting(AssignedResponsibility::name)
                .containsExactly("Keep timesheets", "Review juniors");
        AssignedResponsibility back = manager.responsibilitiesOf(role.id()).get(1);
        assertThat(back).isEqualTo(assigned);
        assertSameFields(back, assigned);
    }

    @Test
    void refusals() {
        PartyRole role = employAlice();
        manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null);
        flushAndClear();

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Fly planes", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8");
        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Keep timesheets", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("comes with the role");
        assertThat(rows("assigned_responsibility")).isEqualTo(2);
    }

    @Test
    void refusedWhenRequirementsUnmet() {
        capabilities(34, 2);
        PartyRole role = manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE);

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8");
    }

    @Test
    void unknownRole() {
        PartyRoleIdentifier nobody = new PartyRoleIdentifier("nobody");

        assertThatThrownBy(() -> manager.assignResponsibility(nobody, "Review juniors", ValidityPeriod.ALWAYS, null,
                facts("seniority", 5)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.responsibilitiesOf(nobody)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void explicitFactsIgnoreRecordedCapabilities() {
        capabilities(16, 5);

        PartyRole role = manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE, facts("age", 40));

        assertThat(manager.rolesOf(alice.id())).containsExactly(role);
    }

    @Test
    void assessSatisfiedAndNot() {
        PartyRole role = employAlice();
        manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null);
        flushAndClear();

        assertThat(manager.assess(role.id(), "Review juniors", facts("reviewsDone", 4))).isTrue();
        assertThat(manager.assess(role.id(), "Review juniors", facts("reviewsDone", 3))).isFalse();
    }

    @Test
    @DisplayName("§5.9 capabilities survive the database; recording again replaces them")
    void capabilitiesSurvive() {
        assertThat(manager.capabilitiesOf(alice.id())).isEqualTo(Capabilities.none(alice.id()));
        Capabilities recorded = new Capabilities(alice.id(), RuleContext.named("alice")
                .withVariable("age", new BigDecimal("34"))
                .withProposition("driver", true)
                .withDateVariable("hired", T));
        manager.recordCapabilities(new Capabilities(alice.id(), facts("age", 1)));
        manager.recordCapabilities(recorded);
        flushAndClear();

        assertSameFields(manager.capabilitiesOf(alice.id()), recorded);
        assertThat(rows("party_capabilities")).isEqualTo(1);
    }

    @Test
    void capabilitiesNeedAKnownParty() {
        PartyIdentifier nobody = new PartyIdentifier("nobody");

        assertThatThrownBy(() -> manager.recordCapabilities(Capabilities.none(nobody)))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.capabilitiesOf(nobody)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§5.9 a relationship's requirements use both parties' capabilities")
    void relationshipRequirementsUseBothPartiesCapabilities() {
        PartyRelationshipType trusted = new PartyRelationshipType("Trusted employment", null,
                Set.of(new PartyRelationshipConstraint("Employer", "Employee")), rules("trusted", "trust >= 3"));
        PartyRole employer = manager.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = manager.assignRole(alice.id(), RelationshipFixtures.EMPLOYEE);
        manager.recordCapabilities(new Capabilities(acme.id(), facts("trust", 1)));
        manager.recordCapabilities(new Capabilities(alice.id(), facts("trust", 5)));
        flushAndClear();

        assertThat(manager.formRelationship(employer.id(), employee.id(), trusted).type()).isEqualTo(trusted);
    }
}
