package dev.archetypes.example.kitchen;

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
 * The kitchen's role and relationship types come from its migrations (db/kitchen), not from code. Each, read back
 * through the manager, is exactly the definition below, so a hand-edited script can't drift unnoticed.
 */
@SpringBootTest
class SeededTypesTest {

    private static final Set<PartyRoleConstraint> ORGANIZATION = Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION));
    private static final Set<PartyRoleConstraint> PERSON = Set.of(new PartyRoleConstraint(PartyKind.PERSON));

    private static final Responsibility CHECK_FRIDGE = new Responsibility("Check fridge",
            "the fridge is at or below 5C", rules("fridge cold", "fridgeTemp <= 5"), null);

    static final List<PartyRoleType> ROLE_TYPES = List.of(
            new PartyRoleType("Kitchen business", "runs kitchen sites", ORGANIZATION),
            new PartyRoleType("Kitchen site", "a kitchen whose staff run checklists", ORGANIZATION),
            new PartyRoleType("Kitchen staff", "works in a kitchen", PERSON),
            new PartyRoleType("Kitchen manager", "runs the kitchen and signs off its logs", PERSON, null, Set.of(),
                    Set.of(new Responsibility("Sign off food-safety log", "reviews and signs a run", null,
                            rules("food safety trained", "foodSafetyLevel >= 2")))),
            new PartyRoleType("Opening chef", "opens the kitchen and runs the opening checks", PERSON, null,
                    Set.of(CHECK_FRIDGE,
                            new Responsibility("Check freezer", "the freezer is at or below -18C",
                                    rules("freezer cold", "freezerTemp <= -18"), null),
                            new Responsibility("Check hand wash", "the hand-wash station is stocked",
                                    rules("hand wash stocked", "handWashStocked"), null)),
                    Set.of()),
            new PartyRoleType("Closing chef", "closes the kitchen and runs the closing checks", PERSON, null,
                    Set.of(CHECK_FRIDGE,
                            new Responsibility("Check surfaces", "the work surfaces are sanitised",
                                    rules("surfaces sanitised", "surfacesSanitised"), null),
                            new Responsibility("Check bins", "the bins are emptied",
                                    rules("bins emptied", "binsEmptied"), null)),
                    Set.of()));

    static final List<PartyRelationshipType> RELATIONSHIP_TYPES = List.of(
            new PartyRelationshipType("Site of", "a business runs a kitchen site",
                    Set.of(new PartyRelationshipConstraint("Kitchen business", "Kitchen site"))),
            new PartyRelationshipType("Works at", "a person is employed at a kitchen site",
                    Set.of(new PartyRelationshipConstraint("Kitchen site", "Kitchen staff"))));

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
