package dev.archetypes.partyrelationship;

import static dev.archetypes.partyrelationship.Fixtures.EMPLOYER;
import static dev.archetypes.partyrelationship.Fixtures.RESPONSIBLE_EMPLOYEE;
import static dev.archetypes.partyrelationship.Fixtures.REVIEWS;
import static dev.archetypes.partyrelationship.Fixtures.TIMESHEETS;
import static dev.archetypes.partyrelationship.Fixtures.rules;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.rule.MissingFactException;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** §5.8–5.9: responsibilities come with roles or are given to them, checked against capabilities. */
class ResponsibilitiesTest {

    private static final Instant T = Instant.parse("2026-12-23T09:00:00Z");

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));
    private final PartyManager parties = new InMemoryPartyManager();
    private final PartyRelationshipManager manager = new InMemoryPartyRelationshipManager(parties);

    @BeforeEach
    void registerParties() {
        parties.addParty(acme);
        parties.addParty(alice);
    }

    private static RuleContext facts(String name, int value) {
        return RuleContext.named("facts").withVariable(name, BigDecimal.valueOf(value));
    }

    private void capabilities(int age, int seniority) {
        manager.recordCapabilities(new Capabilities(alice.id(), RuleContext.named("alice")
                .withVariable("age", BigDecimal.valueOf(age))
                .withVariable("seniority", BigDecimal.valueOf(seniority))));
    }

    private PartyRole employAlice() {
        capabilities(34, 5);
        return manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE);
    }

    @Test
    @DisplayName("§5.8 a role comes with its type's mandatory responsibilities")
    void aRoleComesWithItsMandatoryResponsibilities() {
        PartyRole role = employAlice();

        assertThat(manager.responsibilitiesOf(role.id())).singleElement().satisfies(assigned -> {
            assertThat(assigned.name()).isEqualTo("Keep timesheets");
            assertThat(assigned.mandatory()).isTrue();
            assertThat(assigned.period()).isEqualTo(ValidityPeriod.ALWAYS);
            assertThat(assigned.assignedBy()).isNull();
            assertThat(assigned.role()).isEqualTo(role.id());
        });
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
    @DisplayName("§5.9 with no recorded age, the requirement can't be checked")
    void noRecordedAgeMeansTheRequirementCantBeChecked() {
        assertThatThrownBy(() -> manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE))
                .isInstanceOf(MissingFactException.class)
                .satisfies(e -> assertThat(((MissingFactException) e).factName()).isEqualTo("age"));
    }

    @Test
    @DisplayName("§5.8 a mandatory responsibility whose requirements fail leaves no role")
    void aFailingMandatoryRequirementLeavesNoRole() {
        capabilities(34, 5);
        Responsibility leadership = new Responsibility("Lead the team", null, null, rules("veteran", "seniority >= 10"));
        PartyRoleType lead = new PartyRoleType("Team leader", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)),
                null, Set.of(leadership), Set.of());

        assertThatThrownBy(() -> manager.assignRole(alice.id(), lead))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8")
                .hasMessageContaining("Lead the team");
        assertThat(manager.rolesOf(alice.id())).isEmpty();
    }

    @Test
    @DisplayName("§5.8 an optional responsibility is given when its requirements are met")
    void anOptionalResponsibilityIsAssignedWhenItsRequirementsAreMet() {
        PartyRole role = employAlice();
        PartySignature byAcme = new PartySignature(acme.id(), T, "annual review", null);

        AssignedResponsibility assigned =
                manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.from(T), byAcme);

        assertThat(assigned.responsibility()).isEqualTo(REVIEWS);
        assertThat(assigned.mandatory()).isFalse();
        assertThat(assigned.period()).isEqualTo(ValidityPeriod.from(T));
        assertThat(assigned.assignedBy()).isEqualTo(byAcme);
        assertThat(manager.responsibilitiesOf(role.id())).extracting(AssignedResponsibility::name)
                .containsExactly("Keep timesheets", "Review juniors");
    }

    @Test
    @DisplayName("§5.8 an optional responsibility whose requirements aren't met is refused")
    void refusedWhenRequirementsUnmet() {
        capabilities(34, 2);
        PartyRole role = manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE);

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8");
        assertThat(manager.responsibilitiesOf(role.id())).hasSize(1);
    }

    @Test
    @DisplayName("§5.8 only responsibilities the role type defines can be given")
    void refusedWhenTheTypeDoesNotDefineIt() {
        PartyRole role = employAlice();

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Fly planes", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8")
                .hasMessageContaining("Fly planes");
    }

    @Test
    @DisplayName("§5.8 mandatory responsibilities come with the role, so they can't be given again")
    void refusedForAMandatoryName() {
        PartyRole role = employAlice();

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), TIMESHEETS.name(), ValidityPeriod.ALWAYS, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§5.8");
    }

    @Test
    void refusedTwice() {
        PartyRole role = employAlice();
        manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null);

        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already");
        assertThat(manager.responsibilitiesOf(role.id())).hasSize(2);
    }

    @Test
    void unknownRole() {
        PartyRoleIdentifier nobody = new PartyRoleIdentifier("nobody");

        assertThatThrownBy(() -> manager.assignResponsibility(nobody, "Review juniors", ValidityPeriod.ALWAYS, null))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.responsibilitiesOf(nobody)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> manager.assess(nobody, "Review juniors", facts("reviewsDone", 4)))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("facts given explicitly are used instead of recorded capabilities")
    void explicitFactsIgnoreRecordedCapabilities() {
        capabilities(16, 5);

        PartyRole role = manager.assignRole(alice.id(), RESPONSIBLE_EMPLOYEE, facts("age", 40));

        assertThat(manager.rolesOf(alice.id())).containsExactly(role);
        assertThatThrownBy(() -> manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS,
                null, facts("seniority", 1)))
                .isInstanceOf(RuleViolationException.class);
        assertThat(manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null,
                facts("seniority", 9)).name()).isEqualTo("Review juniors");
    }

    @Test
    @DisplayName("§5.8 an assigned responsibility is assessed by its conditions of satisfaction")
    void assessSatisfiedAndNot() {
        PartyRole role = employAlice();
        manager.assignResponsibility(role.id(), "Review juniors", ValidityPeriod.ALWAYS, null);

        assertThat(manager.assess(role.id(), "Review juniors", facts("reviewsDone", 4))).isTrue();
        assertThat(manager.assess(role.id(), "Review juniors", facts("reviewsDone", 3))).isFalse();
        assertThat(manager.assess(role.id(), "Keep timesheets", facts("timesheetsLate", 0))).isTrue();
    }

    @Test
    void assessingAResponsibilityNotGivenToTheRoleFails() {
        PartyRole role = employAlice();

        assertThatThrownBy(() -> manager.assess(role.id(), "Review juniors", facts("reviewsDone", 4)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Review juniors");
    }

    @Test
    void anEmployerRoleHasNoResponsibilities() {
        PartyRole role = manager.assignRole(acme.id(), EMPLOYER);

        assertThat(manager.responsibilitiesOf(role.id())).isEmpty();
    }
}
