package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.AssignedResponsibility;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * With the demo on, Alice is Acme's employee with responsibilities to show (Phase 11, §5.8–5.9).
 *
 * <p>The extra property gives this test its own context: sharing {@link WidgetSaleRunnerTest}'s would start the
 * runners before that test captures their output.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=employment-runner-test"})
class EmploymentRunnerTest {

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Test
    void aliceIsAcmesEmployee() {
        Party alice = parties.findPartiesByName("Alice Smith").getFirst();
        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();

        assertThat(manager.capabilitiesOf(alice.id()).facts().findElement("seniority")).isPresent();
        assertThat(manager.rolesOf(alice.id())).singleElement().satisfies(role -> {
            assertThat(role.type().name()).isEqualTo("Employee");
            assertThat(manager.responsibilitiesOf(role.id())).extracting(AssignedResponsibility::name)
                    .containsExactly("Keep timesheets", "Review juniors");
            assertThat(manager.responsibilitiesOf(role.id()).get(1).assignedBy().partyIdentifier())
                    .isEqualTo(acme.id());
            assertThat(manager.relationshipsOf(role.id())).singleElement()
                    .satisfies(employment -> assertThat(employment.type().name()).isEqualTo("Employment"));
        });
        PartyRole employer = manager.rolesOf(acme.id()).getFirst();
        assertThat(employer.type().name()).isEqualTo("Employer");
        assertThat(manager.findRoleType("Employee").orElseThrow().requirementsForRole()).isNotNull();
        assertThat(manager.assess(manager.rolesOf(alice.id()).getFirst().id(), "Review juniors",
                dev.archetypes.rule.RuleContext.named("year").withVariable("reviewsDone", BigDecimal.valueOf(4))))
                .isTrue();
    }
}
