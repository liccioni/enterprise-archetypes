package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.example.kitchen.web.AlertView;
import dev.archetypes.example.kitchen.web.ChecklistView;
import dev.archetypes.example.kitchen.web.OverviewView.SiteOverview;
import dev.archetypes.example.kitchen.web.ReadingPoint;
import dev.archetypes.example.kitchen.web.RunView;
import dev.archetypes.example.kitchen.web.StaffView;
import dev.archetypes.party.PartyIdentifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.Bean;

/**
 * The demo, seeded on start under its property with the clock at noon on 5 January 2027: Harbour Kitchens Ltd's two
 * sites, their four staff and four checklists, and the week up to yesterday, every result a real assessment.
 */
@SpringBootTest(properties = KitchenRunner.ENABLED + "=true")
class KitchenRunnerTest {

    static final LocalDate TODAY = LocalDate.parse("2027-01-05");

    @TestConfiguration
    static class FixedClock {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T12:00:00Z");
        }
    }

    @Autowired
    KitchenRunner runner;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    Checklists checklists;

    @Autowired
    Runs runs;

    @Autowired
    Alerts alerts;

    @Autowired
    Overview overview;

    private Map<String, SiteEntity> sites;

    @BeforeEach
    void sitesByName() {
        sites = directory.sites().stream()
                .collect(Collectors.toMap(site -> directory.summary(site).name(), Function.identity()));
    }

    @Test
    void twoSitesOfHarbourKitchens() {
        assertThat(sites).containsOnlyKeys("Harbour Café", "Central Kitchen");
        assertThat(sites.values()).allSatisfy(site -> {
            assertThat(site.timeZone()).isEqualTo("Europe/London");
            assertThat(directory.summary(site).businessName()).isEqualTo("Harbour Kitchens Ltd");
        });
    }

    @Test
    void fourStaffWithTheirKitchenRoles() {
        assertThat(directory.staff(cafe())).extracting(StaffView::name, StaffView::roles).containsExactly(
                tuple("Jo Reed", List.of("Kitchen staff", "Opening chef")),
                tuple("Morgan Lee", List.of("Kitchen manager", "Kitchen staff")),
                tuple("Priya Shah", List.of("Closing chef", "Kitchen staff")),
                tuple("Sam Okafor", List.of("Kitchen staff", "Opening chef")));
        assertThat(directory.staff(central())).extracting(StaffView::name)
                .containsExactly("Morgan Lee", "Priya Shah", "Sam Okafor");
    }

    @Test
    void openingAndClosingChecksAtEachSite() {
        for (String site : List.of(cafe(), central())) {
            List<ChecklistView> ofSite = checklists.ofSite(site);
            assertThat(ofSite).extracting(ChecklistView::name).containsExactly("Closing checks", "Opening checks");
            assertThat(ofSite.get(1).checks()).extracting(check -> check.rule().toString()).containsExactly(
                    rule("fridge cold", "fridgeTemp <= 5"), rule("freezer cold", "freezerTemp <= -18"),
                    rule("hand wash stocked", "handWashStocked"));
        }
    }

    @Test
    void aWeekOfRunsUpToYesterdayWithOneMissedOpening() {
        assertThat(businessDates(cafe(), "Opening checks")).containsExactlyElementsOf(week());
        assertThat(businessDates(cafe(), "Closing checks")).containsExactlyElementsOf(week());
        assertThat(businessDates(central(), "Closing checks")).containsExactlyElementsOf(week());
        assertThat(businessDates(central(), "Opening checks"))
                .containsExactlyElementsOf(week().stream().filter(date -> !date.equals(TODAY.minusDays(2))).toList());
    }

    @Test
    void freezersReadBetweenMinus22AndMinus19ExceptTheFailedReading() {
        List<ReadingPoint> cafe = overview.readings(cafe(), "freezerTemp", TODAY.minusDays(7), TODAY.minusDays(1));
        assertThat(cafe).hasSize(7);
        assertThat(cafe).filteredOn(point -> !point.date().equals(TODAY.minusDays(4)))
                .allSatisfy(point -> assertThat(point.value()).isBetween(BigDecimal.valueOf(-22),
                        BigDecimal.valueOf(-19)));
        assertThat(cafe).filteredOn(point -> point.date().equals(TODAY.minusDays(4)))
                .extracting(ReadingPoint::value).containsExactly(BigDecimal.valueOf(-12));
        assertThat(overview.readings(central(), "freezerTemp", TODAY.minusDays(7), TODAY.minusDays(1)))
                .hasSize(6)
                .allSatisfy(point -> assertThat(point.value()).isBetween(BigDecimal.valueOf(-22),
                        BigDecimal.valueOf(-19)));
    }

    @Test
    void theFailedFreezerReadingFourDaysAgoStaysOpen() {
        assertThat(alerts.list(cafe(), true)).filteredOn(alert -> alert.kind().equals(Alerts.FAILED_CHECK))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.businessDate()).isEqualTo(TODAY.minusDays(4));
                    assertThat(alert.checklistName()).isEqualTo("Opening checks");
                    assertThat(alert.note()).isEqualTo("Failed: Freezer at or below -18C");
                });
    }

    @Test
    void morganResolvedTheFailedClosingRunThreeDaysAgo() {
        assertThat(alerts.list(central(), false)).singleElement().satisfies(alert -> {
            assertThat(alert.kind()).isEqualTo(Alerts.FAILED_CHECK);
            assertThat(alert.businessDate()).isEqualTo(TODAY.minusDays(3));
            assertThat(alert.checklistName()).isEqualTo("Closing checks");
            assertThat(alert.failedChecks()).containsExactly("Fridge at or below 5C");
            assertThat(alert.resolvedByName()).isEqualTo("Morgan Lee");
            assertThat(alert.note()).isEqualTo("door seal replaced");
        });
    }

    @Test
    void oneMissedOpeningWindowAtCentralKitchenTwoDaysAgo() {
        List<AlertView> beforeToday = alerts.list(null, null).stream()
                .filter(alert -> alert.kind().equals(Alerts.MISSED_WINDOW))
                .filter(alert -> alert.businessDate().isBefore(TODAY))
                .toList();
        assertThat(beforeToday).singleElement().satisfies(alert -> {
            assertThat(alert.siteName()).isEqualTo("Central Kitchen");
            assertThat(alert.checklistName()).isEqualTo("Opening checks");
            assertThat(alert.businessDate()).isEqualTo(TODAY.minusDays(2));
            assertThat(alert.open()).isTrue();
        });
    }

    @Test
    void morganSignedOffEveryRunButYesterdays() {
        List<RunView> all = List.of(cafe(), central()).stream()
                .flatMap(site -> checklists.ofSite(site).stream())
                .flatMap(checklist -> runs.ofChecklist(checklist.id()).stream())
                .toList();
        assertThat(all).hasSize(27);
        assertThat(all).filteredOn(run -> run.businessDate().isBefore(TODAY.minusDays(1)))
                .hasSize(23)
                .allSatisfy(run -> {
                    assertThat(run.signedOffByName()).isEqualTo("Morgan Lee");
                    assertThat(run.signedOffAt()).isBefore(TODAY.atStartOfDay().toInstant(java.time.ZoneOffset.UTC));
                });
        assertThat(all).filteredOn(run -> run.businessDate().equals(TODAY.minusDays(1)))
                .hasSize(4)
                .allSatisfy(run -> assertThat(run.signedOffBy()).isNull());
        assertThat(all).allSatisfy(run -> assertThat(run.late()).isFalse());
    }

    @Test
    void theTraineeCantSignOffYesterdaysRun() {
        String opening = checklists.ofSite(cafe()).get(1).id();
        RunView yesterday = runs.ofChecklist(opening).getFirst();
        PartyIdentifier jo = directory.staff(cafe()).stream()
                .filter(member -> member.name().equals("Jo Reed"))
                .map(member -> new PartyIdentifier(member.party()))
                .findFirst().orElseThrow();

        assertThatThrownBy(() -> runs.signOff(yesterday.id(), jo))
                .isInstanceOf(RequirementNotMetException.class)
                .hasMessageContaining("food safety trained (foodSafetyLevel)");
    }

    @Test
    void theOverviewListsBothSites() {
        assertThat(overview.overview().sites()).extracting(SiteOverview::name)
                .containsExactly("Central Kitchen", "Harbour Café");
    }

    @Test
    void runningAgainSeedsNothingMore() {
        runner.seed();

        assertThat(directory.sites()).hasSize(2);
    }

    @Test
    void itSeedsBeforeTheWebServerStarts() {
        assertThat(runner.getPhase()).isLessThan(WebServerApplicationContext.START_STOP_LIFECYCLE_PHASE);
        assertThat(runner.isRunning()).isTrue();

        runner.stop();
        assertThat(runner.isRunning()).isFalse();
        runner.start();

        assertThat(runner.isRunning()).isTrue();
        assertThat(directory.sites()).hasSize(2);
    }

    private String cafe() {
        return sites.get("Harbour Café").id();
    }

    private String central() {
        return sites.get("Central Kitchen").id();
    }

    private List<LocalDate> businessDates(String site, String checklist) {
        String id = checklists.ofSite(site).stream()
                .filter(view -> view.name().equals(checklist))
                .findFirst().orElseThrow().id();
        return runs.ofChecklist(id).stream().map(RunView::businessDate).sorted().toList();
    }

    /** The seven days up to yesterday, oldest first. */
    private static List<LocalDate> week() {
        return TODAY.minusDays(7).datesUntil(TODAY).toList();
    }

    private static String rule(String name, String condition) {
        return dev.archetypes.example.persistence.rule.RuleSetJson
                .node(KitchenFixtures.rules(name, condition)).toString();
    }
}
