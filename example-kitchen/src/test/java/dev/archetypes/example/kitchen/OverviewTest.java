package dev.archetypes.example.kitchen;

import static dev.archetypes.example.kitchen.KitchenFixtures.readings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.example.kitchen.web.OverviewView;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Each checklist's status today, with the clock fixed at 08:00 in London. */
@SpringBootTest
class OverviewTest {

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T06:00:00Z");
        }
    }

    @Autowired
    Overview overview;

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

    @Autowired
    TestClock clock;

    private KitchenFixtures fixtures;
    private String site;
    private PartyRoleType chefType;
    private PartyIdentifier chef;

    @BeforeEach
    void aSiteAndAChef() {
        clock.set("2027-01-05T06:00:00Z");
        fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        chefType = fixtures.openingChef();
        chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
    }

    private ChecklistEntity checklist(String name, int from, int to) {
        return checklists.create(site, name, LocalTime.of(from, 0), LocalTime.of(to, 0), chefType.name(),
                List.of(new NewCheck("Fridge at or below 5C", "Check fridge")));
    }

    private RunEntity record(ChecklistEntity checklist, int fridgeTemp, String at) {
        return runs.record(checklist.id(), chef, readings("fridgeTemp", fridgeTemp), Instant.parse(at));
    }

    private OverviewView.SiteOverview mySite() {
        return overview.overview().sites().stream().filter(s -> s.id().equals(site)).findFirst().orElseThrow();
    }

    @Test
    void eachChecklistHasItsStatusForToday() {
        checklist("A due", 7, 9);
        checklist("B missed", 6, 7);
        RunEntity done = record(checklist("C done", 7, 9), 3, "2027-01-05T07:30:00Z");
        record(checklist("D failed", 7, 9), 9, "2027-01-05T07:30:00Z");
        RunEntity late = record(checklist("E late", 6, 7), 3, "2027-01-05T07:30:00Z");
        record(checklist("F late and failed", 6, 7), 9, "2027-01-05T07:45:00Z");
        ChecklistEntity yesterdays = checklist("G ran yesterday only", 7, 9);
        record(yesterdays, 3, "2027-01-04T07:30:00Z");
        clock.set("2027-01-05T08:00:00Z");

        OverviewView.SiteOverview harbour = mySite();

        assertThat(harbour.name()).isEqualTo("Harbour Cafe " + fixtures.suffix);
        assertThat(harbour.timeZone()).isEqualTo("Europe/London");
        assertThat(harbour.today()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(harbour.checklists()).extracting(OverviewView.ChecklistStatus::name,
                OverviewView.ChecklistStatus::status, OverviewView.ChecklistStatus::lateAndFailed).containsExactly(
                tuple("A due", "due", false),
                tuple("B missed", "missed", false),
                tuple("C done", "done", false),
                tuple("D failed", "failed", false),
                tuple("E late", "late", false),
                tuple("F late and failed", "late", true),
                tuple("G ran yesterday only", "due", false));
        assertThat(harbour.checklists().get(2).run()).isEqualTo(done.id());
        assertThat(harbour.checklists().get(4).run()).isEqualTo(late.id());
        assertThat(harbour.checklists().getFirst().run()).isNull();
        assertThat(harbour.checklists().getFirst().windowStart()).isEqualTo(LocalTime.of(7, 0));
        assertThat(harbour.checklists().getFirst().windowEnd()).isEqualTo(LocalTime.of(9, 0));
        // The failed run, the late failed one and the missed window; G's yesterday was created today, so no miss.
        assertThat(harbour.openAlerts()).isEqualTo(3);
    }

    @Test
    void aSiteWithNoChecklistsHasNone() {
        assertThat(mySite().checklists()).isEmpty();
        assertThat(mySite().openAlerts()).isZero();
    }
}
