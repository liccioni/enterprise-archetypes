package dev.archetypes.example.kitchen;

import static dev.archetypes.example.kitchen.KitchenFixtures.readings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.store.AlertEntity;
import dev.archetypes.example.kitchen.store.AlertRepository;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.web.AlertView;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Alerts: a failed run raises one, a window that ends with no run raises one when someone looks, and they resolve. */
@SpringBootTest
class AlertsTest {

    static final String OPENING = "2027-01-05T07:30:00Z";

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock(OPENING);
        }
    }

    @Autowired
    Alerts alerts;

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

    @Autowired
    AlertRepository stored;

    private KitchenFixtures fixtures;
    private String site;
    private PartyRoleType chefType;
    private ChecklistEntity checklist;
    private PartyIdentifier chef;

    @BeforeEach
    void anOpeningChecklistCreatedThisMorning() {
        clock.set(OPENING);
        fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        chefType = fixtures.openingChef();
        checklist = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge"),
                        new NewCheck("Freezer at or below -18C", "Check freezer"),
                        new NewCheck("Hand wash stocked", "Check hand wash")));
        chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
    }

    private List<AlertView> ofSite() {
        return alerts.list(site, null);
    }

    @Test
    void aFailedRunRaisesOneAlertListingItsFailedChecks() {
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -12));

        assertThat(ofSite()).singleElement().satisfies(alert -> {
            assertThat(alert.kind()).isEqualTo(Alerts.FAILED_CHECK);
            assertThat(alert.site()).isEqualTo(site);
            assertThat(alert.siteName()).isEqualTo("Harbour Cafe " + fixtures.suffix);
            assertThat(alert.checklist()).isEqualTo(checklist.id());
            assertThat(alert.checklistName()).isEqualTo("Opening checks");
            assertThat(alert.businessDate()).isEqualTo(LocalDate.of(2027, 1, 5));
            assertThat(alert.run()).isEqualTo(run.id());
            assertThat(alert.raisedAt()).isEqualTo(Instant.parse(OPENING));
            assertThat(alert.open()).isTrue();
            assertThat(alert.note()).isEqualTo("Failed: Freezer at or below -18C, Hand wash stocked");
            assertThat(alert.failedChecks()).containsExactly("Freezer at or below -18C", "Hand wash stocked");
        });
    }

    @Test
    void raisingAFailedRunsAlertAgainChangesNothing() {
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 9, "freezerTemp", -20,
                "handWashStocked", true));

        AlertEntity again = alerts.raiseFailed(run);

        assertThat(ofSite()).singleElement().satisfies(alert -> {
            assertThat(alert.id()).isEqualTo(again.id());
            assertThat(alert.note()).isEqualTo("Failed: Fridge at or below 5C");
        });
    }

    @Test
    void aNoteListingVeryManyFailedChecksIsCutToFitItsColumn() {
        String label = "x".repeat(Checklists.LABEL_LENGTH);
        ChecklistEntity long_ = checklists.create(site, "Long checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), Collections.nCopies(5, new NewCheck(label, "Check fridge")));

        runs.record(long_.id(), chef, readings("fridgeTemp", 9));

        AlertView alert = ofSite().getFirst();
        assertThat(alert.note()).hasSize(Alerts.NOTE_LENGTH).endsWith("...");
        assertThat(alert.failedChecks()).hasSize(5);
    }

    @Test
    void aWindowThatEndsWithNoRunRaisesAMissedAlert() {
        clock.set("2027-01-05T09:00:00Z");
        assertThat(ofSite()).isEmpty();

        clock.set("2027-01-05T09:01:00Z");
        assertThat(ofSite()).singleElement().satisfies(alert -> {
            assertThat(alert.kind()).isEqualTo(Alerts.MISSED_WINDOW);
            assertThat(alert.businessDate()).isEqualTo(LocalDate.of(2027, 1, 5));
            assertThat(alert.run()).isNull();
            assertThat(alert.failedChecks()).isEmpty();
            assertThat(alert.note()).isEqualTo("No run of Opening checks by 09:00");
            assertThat(alert.raisedAt()).isEqualTo(Instant.parse("2027-01-05T09:01:00Z"));
        });
    }

    @Test
    void lookingTwiceRaisesOneMissedAlert() {
        clock.set("2027-01-07T10:00:00Z");

        alerts.raiseMissed(site);
        alerts.raiseMissed(site);

        assertThat(ofSite()).extracting(AlertView::kind, AlertView::businessDate).containsExactly(
                tuple(Alerts.MISSED_WINDOW, LocalDate.of(2027, 1, 7)),
                tuple(Alerts.MISSED_WINDOW, LocalDate.of(2027, 1, 6)),
                tuple(Alerts.MISSED_WINDOW, LocalDate.of(2027, 1, 5)));
    }

    @Test
    void missedWindowsCanBeRaisedAsOfAnEarlierMoment() {
        clock.set("2027-01-09T10:00:00Z");

        alerts.raiseMissed(site, Instant.parse("2027-01-06T08:00:00Z"));

        assertThat(stored.findBySiteId(site)).extracting(AlertEntity::businessDate)
                .containsExactly(LocalDate.of(2027, 1, 5));
    }

    @Test
    void aWindowEndsInTheSitesTimeZone() {
        String tokyo = directory.addSite(fixtures.organization("Tokyo Kitchens KK"),
                fixtures.organization("Tokyo Cafe"), ZoneId.of("Asia/Tokyo")).id();
        // 07:30Z is 16:30 in Tokyo: the 07:00-09:00 window there has ended today.
        checklists.create(tokyo, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0), chefType.name(),
                List.of(new NewCheck("Fridge at or below 5C", "Check fridge")));

        assertThat(alerts.list(tokyo, true)).singleElement()
                .extracting(AlertView::businessDate).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(ofSite()).isEmpty();
    }

    @Test
    void aLateRunBeforeAnyoneLooksMeansNoMissedAlert() {
        clock.set("2027-01-05T09:30:00Z");
        runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -20, "handWashStocked", true));

        assertThat(ofSite()).isEmpty();
    }

    @Test
    void aLateRunAfterAMissedAlertLeavesItOpen() {
        clock.set("2027-01-05T09:30:00Z");
        alerts.raiseMissed(site);
        runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -20, "handWashStocked", true));

        assertThat(alerts.list(site, true)).singleElement().satisfies(alert -> {
            assertThat(alert.kind()).isEqualTo(Alerts.MISSED_WINDOW);
            assertThat(alert.open()).isTrue();
        });
    }

    @Test
    void resolvingNeedsANoteAndHappensOnce() {
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -12,
                "handWashStocked", true));
        String alert = ofSite().getFirst().id();
        PartyIdentifier manager = fixtures.qualifiedManager();

        assertThatThrownBy(() -> alerts.resolve(alert, manager, "  "))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("note is required");
        assertThatThrownBy(() -> alerts.resolve(alert, manager, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("note is required");
        assertThatThrownBy(() -> alerts.resolve(alert, manager, "x".repeat(Alerts.NOTE_LENGTH + 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("note is longer than 2000 characters");
        clock.set("2027-01-05T10:00:00Z");

        alerts.resolve(alert, manager, "door seal replaced");

        AlertView resolved = alerts.view(alert);
        assertThat(resolved.open()).isFalse();
        assertThat(resolved.resolvedBy()).isEqualTo(manager.identifier());
        assertThat(resolved.resolvedByName()).isEqualTo("Morgan Lee " + fixtures.suffix);
        assertThat(resolved.resolvedAt()).isEqualTo(Instant.parse("2027-01-05T10:00:00Z"));
        assertThat(resolved.note()).isEqualTo("door seal replaced");
        assertThat(resolved.run()).isEqualTo(run.id());
        assertThat(resolved.failedChecks()).containsExactly("Freezer at or below -18C");
        assertThatThrownBy(() -> alerts.resolve(alert, manager, "again"))
                .isInstanceOf(KitchenConflictException.class).hasMessage("alert " + alert + " is already resolved");
        assertThat(alerts.list(site, true)).isEmpty();
        assertThat(alerts.list(site, false)).extracting(AlertView::id).containsExactly(alert);
    }

    @Test
    void resolvingNeedsAKnownAlertAndParty() {
        runs.record(checklist.id(), chef, readings("fridgeTemp", 9, "freezerTemp", -20, "handWashStocked", true));
        String alert = ofSite().getFirst().id();

        assertThatThrownBy(() -> alerts.resolve("nope", chef, "fixed"))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no alert nope");
        assertThatThrownBy(() -> alerts.resolve(alert, null, "fixed"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("party is required");
        assertThatThrownBy(() -> alerts.resolve(alert, new PartyIdentifier("ghost"), "fixed"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no party ghost");
        assertThatThrownBy(() -> alerts.list("nope", null)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void openAlertsComeFirstThenTheNewest() {
        clock.set("2027-01-06T08:00:00Z");
        runs.record(checklist.id(), chef, readings("fridgeTemp", 9, "freezerTemp", -20, "handWashStocked", true));
        String missed = alerts.list(site, null).stream()
                .filter(alert -> alert.kind().equals(Alerts.MISSED_WINDOW)).findFirst().orElseThrow().id();
        alerts.resolve(missed, chef, "we were closed");
        clock.set("2027-01-07T08:00:00Z");
        runs.record(checklist.id(), chef, readings("fridgeTemp", 9, "freezerTemp", -20, "handWashStocked", true));

        assertThat(ofSite()).extracting(AlertView::kind, AlertView::businessDate, AlertView::open).containsExactly(
                tuple(Alerts.FAILED_CHECK, LocalDate.of(2027, 1, 7), true),
                tuple(Alerts.FAILED_CHECK, LocalDate.of(2027, 1, 6), true),
                tuple(Alerts.MISSED_WINDOW, LocalDate.of(2027, 1, 5), false));
    }
}
