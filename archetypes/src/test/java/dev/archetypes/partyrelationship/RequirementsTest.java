package dev.archetypes.partyrelationship;

import static dev.archetypes.partyrelationship.Fixtures.EMPLOYER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleOverride;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequirementsTest {

    private static final RuleSet ADULT = RuleSet.of("adult", Rule.builder("isAdult")
            .variable("age")
            .variable("minimumAge")
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO)
            .build());
    private static final RuleSet SIGNED = RuleSet.of("signed",
            Rule.builder("contractIsSigned").proposition("contractSigned").build());

    private static final PartyRoleType ADULT_EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)), ADULT);
    private static final PartyRelationshipType SIGNED_EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")), SIGNED);

    private final Organization acme = Organization.of(new PartyIdentifier("acme"), OrganizationName.of("Acme Ltd"));
    private final Person alice = Person.of(new PartyIdentifier("alice"), PersonName.of("Alice", "Smith"));

    private final PartyManager parties = new InMemoryPartyManager();
    private final PartyRelationshipManager relationships = new InMemoryPartyRelationshipManager(parties);

    @BeforeEach
    void registerParties() {
        parties.addParty(acme);
        parties.addParty(alice);
    }

    private static RuleContext aged(int age) {
        return RuleContext.named("hiring")
                .withVariable("age", BigDecimal.valueOf(age))
                .withVariable("minimumAge", BigDecimal.valueOf(18));
    }

    @Test
    @DisplayName("§5.7 a role type can carry requirements; without them it has none")
    void typesCarryOptionalRequirements() {
        assertThat(ADULT_EMPLOYEE.requirementsForRole()).isEqualTo(ADULT);
        assertThat(EMPLOYER.requirementsForRole()).isNull();
        assertThat(SIGNED_EMPLOYMENT.requirementsForRelationship()).isEqualTo(SIGNED);
        assertThat(Fixtures.EMPLOYMENT.requirementsForRelationship()).isNull();
    }

    @Test
    @DisplayName("§5.7 a role can require more than the kind of party")
    void roleRequirements() {
        PartyRole role = relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(30));
        assertThat(relationships.rolesOf(alice.id())).containsExactly(role);

        PartyRelationshipManager fresh = new InMemoryPartyRelationshipManager(parties);
        assertThatThrownBy(() -> fresh.assignRole(alice.id(), ADULT_EMPLOYEE, aged(16)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Employee")
                .hasMessageContaining("adult")
                .extracting(e -> ((RuleViolationException) e).section())
                .isEqualTo("§5.7");
        assertThat(fresh.rolesOf(alice.id())).isEmpty();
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
        RuleContext context = aged(16).withRuleOverride(workExperience);

        PartyRole role = relationships.assignRole(alice.id(), ADULT_EMPLOYEE, context);

        assertThat(relationships.rolesOf(alice.id())).containsExactly(role);
        assertThat(context.findRuleOverride("isAdult")).contains(workExperience);
    }

    @Test
    @DisplayName("§5.7 a relationship can require more than the role pair")
    void relationshipRequirements() {
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), ADULT_EMPLOYEE, aged(30));

        assertThatThrownBy(() -> relationships.formRelationship(employer.id(), employee.id(), SIGNED_EMPLOYMENT,
                        RuleContext.named("hiring").withProposition("contractSigned", false)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Employment")
                .hasMessageContaining("signed");
        assertThat(relationships.relationshipsOf(employer.id())).isEmpty();

        PartyRelationship employment = relationships.formRelationship(employer.id(), employee.id(),
                SIGNED_EMPLOYMENT, RuleContext.named("hiring").withProposition("contractSigned", true));
        assertThat(relationships.relationshipsOf(employer.id())).containsExactly(employment);
    }

    @Test
    @DisplayName("§5.9 a relationship's requirements use both parties' capabilities; the supplier's win a clash")
    void relationshipRequirementsUseBothPartiesCapabilities() {
        PartyRelationshipType trusted = new PartyRelationshipType("Trusted employment", null,
                Set.of(new PartyRelationshipConstraint("Employer", "Employee")), Fixtures.rules("trusted", "trust >= 3"));
        PartyRole employer = relationships.assignRole(acme.id(), EMPLOYER);
        PartyRole employee = relationships.assignRole(alice.id(), Fixtures.EMPLOYEE);
        relationships.recordCapabilities(new Capabilities(acme.id(),
                RuleContext.named("acme").withVariable("trust", BigDecimal.ONE)));
        relationships.recordCapabilities(new Capabilities(alice.id(),
                RuleContext.named("alice").withVariable("trust", BigDecimal.valueOf(5))));

        assertThat(relationships.formRelationship(employer.id(), employee.id(), trusted).type()).isEqualTo(trusted);
    }
}
