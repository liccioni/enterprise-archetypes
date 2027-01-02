package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * The shop's role and relationship types come from its migrations (db/shop), not from code. Each, read back through
 * the manager, is exactly the definition below, so a hand-edited script can't drift unnoticed.
 */
@SpringBootTest
class SeededTypesTest {

    private static final PartyRoleConstraint ORGANIZATION = new PartyRoleConstraint(PartyKind.ORGANIZATION);
    private static final PartyRoleConstraint PERSON = new PartyRoleConstraint(PartyKind.PERSON);

    static final List<PartyRoleType> ROLE_TYPES = List.of(
            new PartyRoleType("Employer", "employs people", Set.of(ORGANIZATION)),
            new PartyRoleType("Employee", "works for an employer", Set.of(PERSON), rules("adult", "age >= 18"),
                    Set.of(new Responsibility("Keep timesheets", "fill in the week's timesheet by Friday",
                            rules("on time", "timesheetsLate = 0"), null)),
                    Set.of(new Responsibility("Review juniors", "review each junior's work twice a year",
                            rules("enough reviews", "reviewsDone >= 4"), rules("senior", "seniority >= 3")))),
            new PartyRoleType("Customer", "buys, or may buy, goods or services", Set.of(PERSON, ORGANIZATION)),
            new PartyRoleType("Customer agent", "acts on behalf of a customer", Set.of(PERSON, ORGANIZATION)),
            new PartyRoleType("Customer service representative", "deals with customers for the business",
                    Set.of(PERSON)));

    static final List<PartyRelationshipType> RELATIONSHIP_TYPES = List.of(
            new PartyRelationshipType("Employment", "a person works for an organization",
                    Set.of(new PartyRelationshipConstraint("Employer", "Employee"))));

    @Autowired
    PartyRelationshipManager manager;

    @Test
    void everySeededRoleTypeIsAsDefined() {
        for (PartyRoleType expected : ROLE_TYPES) {
            assertThat(manager.findRoleType(expected.name())).as(expected.name()).contains(expected);
        }
    }

    @Test
    void everySeededRelationshipTypeIsAsDefined() {
        for (PartyRelationshipType expected : RELATIONSHIP_TYPES) {
            assertThat(manager.findRelationshipType(expected.name())).as(expected.name()).contains(expected);
        }
    }

    private static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }
}
