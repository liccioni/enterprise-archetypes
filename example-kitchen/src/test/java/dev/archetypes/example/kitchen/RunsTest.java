package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.kitchen.store.RunEntity;
import dev.archetypes.example.kitchen.web.CheckResultView;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.example.kitchen.web.RunView;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

/** Recording a checklist run, each check assessed by the library, and a manager signing it off. */
@SpringBootTest
class RunsTest {

    static final String OPENING = "2027-01-05T07:30:00Z";

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock(OPENING);
        }
    }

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

    @MockitoSpyBean
    KitchenEvents events;

    private KitchenFixtures fixtures;
    private String site;
    private ChecklistEntity checklist;
    private PartyRoleType chefType;
    private PartyIdentifier chef;

    @BeforeEach
    void anOpeningChecklistAndAChef() {
        clock.set(OPENING);
        fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        chefType = fixtures.openingChef();
        checklist = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge"),
                        new NewCheck("Freezer at or below -18C", "Check freezer"),
                        new NewCheck("Hand wash stocked", "Check hand wash")));
        chef = chefAt(site);
    }

    private PartyIdentifier chefAt(String siteId) {
        PartyIdentifier person = fixtures.person("Sam", "Okafor");
        directory.employ(siteId, person);
        manager.assignRole(person, chefType);
        return person;
    }

    static Map<String, JsonNode> readings(Object... nameAndValue) {
        Map<String, JsonNode> readings = new LinkedHashMap<>();
        for (int i = 0; i < nameAndValue.length; i += 2) {
            Object value = nameAndValue[i + 1];
            readings.put((String) nameAndValue[i], value instanceof Boolean b
                    ? JsonNodeFactory.instance.booleanNode(b)
                    : JsonNodeFactory.instance.numberNode(new BigDecimal(value.toString())));
        }
        return readings;
    }

    private RunEntity recordGood() {
        return runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -20, "handWashStocked",
                true));
    }

    @Test
    void aPassingRunStoresEveryCheckAsPassed() {
        RunEntity run = recordGood();

        RunView view = runs.view(run.id());
        assertThat(view.checklist()).isEqualTo(checklist.id());
        assertThat(view.businessDate()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(view.recordedBy()).isEqualTo(chef.identifier());
        assertThat(view.recordedByName()).isEqualTo("Sam Okafor " + fixtures.suffix);
        assertThat(view.recordedAt()).isEqualTo(Instant.parse(OPENING));
        assertThat(view.late()).isFalse();
        assertThat(view.signedOffBy()).isNull();
        assertThat(view.signedOffByName()).isNull();
        assertThat(view.readings()).containsExactly(Map.entry("fridgeTemp", new BigDecimal("3")),
                Map.entry("freezerTemp", new BigDecimal("-20")), Map.entry("handWashStocked", true));
        assertThat(view.checks()).extracting(CheckResultView::position, CheckResultView::label,
                CheckResultView::responsibility, CheckResultView::passed).containsExactly(
                tuple(1, "Fridge at or below 5C", "Check fridge", true),
                tuple(2, "Freezer at or below -18C", "Check freezer", true),
                tuple(3, "Hand wash stocked", "Check hand wash", true));
        assertThat(view.checks().getFirst().explanation().get("result").asBoolean()).isTrue();
        verify(events, never()).runFailed(any());
    }

    @Test
    void aWarmFreezerFailsItsCheckWithTheLibrarysExplanation() {
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -12,
                "handWashStocked", true));

        CheckResultView freezer = runs.view(run.id()).checks().get(1);
        assertThat(freezer.passed()).isFalse();
        JsonNode explanation = freezer.explanation();
        assertThat(explanation.get("result").asBoolean()).isFalse();
        assertThat(explanation.get("rules").get(0).get("name").asString()).isEqualTo("freezer cold");
        assertThat(explanation.get("rules").get(0).get("steps").get(0).get("value").asString()).isEqualTo("-12");
        verify(events).runFailed(argThat(failed -> failed.id().equals(run.id())));
    }

    @Test
    void aMissingReadingFailsItsCheckNamingTheFact() {
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -20));

        CheckResultView handWash = runs.view(run.id()).checks().get(2);
        assertThat(handWash.passed()).isFalse();
        assertThat(handWash.explanation().get("missing").asString()).isEqualTo("handWashStocked");
        assertThat(handWash.explanation().get("message").asString()).contains("handWashStocked");
    }

    @Test
    void aRecorderWhoDoesntWorkThereIsRefused() {
        PartyIdentifier stranger = fixtures.person("Jo", "Reed");
        manager.assignRole(stranger, chefType);

        assertThatThrownBy(recordBy(stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(stranger.identifier()).hasMessageContaining("doesn't work at");
    }

    @Test
    void aRecorderWithoutTheRoleIsRefused() {
        PartyIdentifier porter = fixtures.person("Pat", "Porter");
        directory.employ(site, porter);

        assertThatThrownBy(recordBy(porter))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(porter.identifier()).hasMessageContaining(chefType.name());
    }

    @Test
    void aRecorderIsRequired() {
        assertThatThrownBy(() -> runs.record(checklist.id(), null, readings("fridgeTemp", 3)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("recordedBy is required");
    }

    private ThrowingCallable recordBy(PartyIdentifier recorder) {
        return () -> runs.record(checklist.id(), recorder, readings("fridgeTemp", 3));
    }

    @Test
    void aChefEmployedAtTwoSitesMayRecordAtEither() {
        String other = directory.addSite(fixtures.organization("Other Kitchens Ltd"),
                fixtures.organization("Central Kitchen"), ZoneId.of("Europe/London")).id();
        directory.employ(other, chef);
        ChecklistEntity there = checklists.create(other, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), List.of(new NewCheck("Fridge at or below 5C", "Check fridge")));

        assertThat(runs.record(there.id(), chef, readings("fridgeTemp", 3)).checklistId()).isEqualTo(there.id());
        assertThat(recordGood().checklistId()).isEqualTo(checklist.id());
    }

    @Test
    void aSecondRunTheSameDayConflicts() {
        recordGood();

        assertThatThrownBy(this::recordGood).isInstanceOf(KitchenConflictException.class)
                .hasMessageContaining("2027-01-05");
    }

    @Test
    void anUnknownChecklistIsNotFound() {
        assertThatThrownBy(() -> runs.record("nope", chef, readings())).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> runs.ofChecklist("nope")).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> runs.view("nope")).isInstanceOf(NoSuchElementException.class)
                .hasMessage("no run nope");
    }

    @Test
    void aRunLateInTheEveningCountsForTheSitesLocalDate() {
        clock.set("2027-06-30T23:30:00Z");

        RunEntity run = recordGood();

        assertThat(run.businessDate()).isEqualTo(LocalDate.of(2027, 7, 1));
        assertThat(runs.view(run.id()).late()).isFalse();
    }

    @Test
    void aRunAfterTheWindowIsLate() {
        clock.set("2027-01-05T09:30:00Z");

        RunEntity run = recordGood();

        assertThat(run.businessDate()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(runs.view(run.id()).late()).isTrue();
    }

    @Test
    void aPastRunCanBeRecordedAtAGivenMomentAndRunsAreListedNewestFirst() {
        RunEntity past = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -20,
                "handWashStocked", true), Instant.parse("2027-01-03T10:00:00Z"));
        RunEntity today = recordGood();

        assertThat(past.businessDate()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(runs.view(past.id()).late()).isTrue();
        assertThat(runs.ofChecklist(checklist.id())).extracting(RunView::id).containsExactly(today.id(), past.id());
    }

    @Test
    void aTraineeCantSignOffAndIsToldTheRequirement() {
        RunEntity run = recordGood();
        PartyIdentifier trainee = fixtures.person("Jo", "Reed");
        fixtures.foodSafetyLevel(trainee, 1);
        fixtures.kitchenManager();

        assertThatThrownBy(() -> runs.signOff(run.id(), trainee))
                .isInstanceOfSatisfying(RequirementNotMetException.class, e -> {
                    assertThat(e.getMessage()).contains("foodSafetyLevel").contains(KitchenRoleTypes.SIGN_OFF);
                    assertThat(e.explanation().get("result").asBoolean()).isFalse();
                });
        assertThat(runs.view(run.id()).signedOffBy()).isNull();
    }

    @Test
    void someoneWithNoRecordedLevelIsToldWhatIsMissing() {
        RunEntity run = recordGood();
        PartyIdentifier newcomer = fixtures.person("New", "Comer");
        fixtures.kitchenManager();

        assertThatThrownBy(() -> runs.signOff(run.id(), newcomer))
                .isInstanceOfSatisfying(RequirementNotMetException.class, e -> {
                    assertThat(e.getMessage()).contains("foodSafetyLevel");
                    assertThat(e.explanation().get("missing").asString()).isEqualTo("foodSafetyLevel");
                });
    }

    @Test
    void someoneQualifiedWithoutTheResponsibilityIsRefused() {
        RunEntity run = recordGood();
        PartyIdentifier qualified = fixtures.person("Quinn", "Able");
        fixtures.foodSafetyLevel(qualified, 3);
        manager.assignRole(qualified, fixtures.kitchenManager());

        assertThatThrownBy(() -> runs.signOff(run.id(), qualified))
                .isInstanceOf(IllegalArgumentException.class)
                .isNotInstanceOf(RequirementNotMetException.class)
                .hasMessageContaining(qualified.identifier()).hasMessageContaining(KitchenRoleTypes.SIGN_OFF);
    }

    @Test
    void aFailedRunCanBeSignedOffOnce() {
        clock.set("2027-01-05T07:45:00Z");
        RunEntity run = runs.record(checklist.id(), chef, readings("fridgeTemp", 3, "freezerTemp", -12,
                "handWashStocked", true));
        PartyIdentifier morgan = fixtures.qualifiedManager();
        clock.set("2027-01-05T10:00:00Z");

        RunEntity signed = runs.signOff(run.id(), morgan);

        assertThat(signed.signedOffBy()).isEqualTo(morgan.identifier());
        assertThat(signed.signedOffAt()).isEqualTo(Instant.parse("2027-01-05T10:00:00Z"));
        RunView view = runs.view(run.id());
        assertThat(view.signedOffByName()).isEqualTo("Morgan Lee " + fixtures.suffix);
        assertThat(view.checks()).extracting(CheckResultView::passed).containsExactly(true, false, true);
        assertThatThrownBy(() -> runs.signOff(run.id(), morgan)).isInstanceOf(KitchenConflictException.class)
                .hasMessageContaining("already signed off");
    }

    @Test
    void signingOffNeedsAKnownRunAndSigner() {
        RunEntity run = recordGood();

        assertThatThrownBy(() -> runs.signOff("nope", fixtures.qualifiedManager()))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> runs.signOff(run.id(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("party is required");
        PartyIdentifier nobody = PartyIdentifier.random();
        assertThatThrownBy(() -> runs.signOff(run.id(), nobody))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no party " + nobody.identifier());
    }
}
