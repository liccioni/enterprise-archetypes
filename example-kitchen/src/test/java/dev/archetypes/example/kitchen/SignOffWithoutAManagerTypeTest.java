package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Before anyone defines the {@code Kitchen manager} role type, no one can sign off. Its own database (the property
 * gives it its own context), so no other test has defined the type there.
 */
@SpringBootTest(properties = "kitchen.test.context=no-manager-type")
class SignOffWithoutAManagerTypeTest {

    @Autowired
    Runs runs;

    @Autowired
    Checklists checklists;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Test
    void noOneCanSignOffUntilTheManagerTypeIsDefined() {
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        String site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"),
                fixtures.organization("Harbour Cafe"), ZoneId.of("Europe/London")).id();
        PartyRoleType chefType = fixtures.openingChef();
        String checklist = checklists.create(site, "Opening checks", LocalTime.of(0, 0), LocalTime.of(23, 59),
                chefType.name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge"))).id();
        PartyIdentifier chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
        RunEntity run = runs.record(checklist, chef, RunsTest.readings("fridgeTemp", 3));

        assertThatThrownBy(() -> runs.signOff(run.id(), chef))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("no role type Kitchen manager with Sign off food-safety log is defined, so no one can"
                        + " sign off");
    }
}
