package dev.archetypes.example.kitchen.web;

import static dev.archetypes.example.kitchen.KitchenFixtures.readings;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.kitchen.Checklists;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.example.kitchen.Runs;
import dev.archetypes.example.kitchen.TestClock;
import dev.archetypes.example.kitchen.web.NewChecklist.NewCheck;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** One reading over time at a site, for the site page's chart. */
@SpringBootTest
@AutoConfigureMockMvc
class ReadingsApiTest {

    @TestConfiguration
    static class SettableClock {
        @Bean
        TestClock clock() {
            return new TestClock("2027-01-05T07:30:00Z");
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Autowired
    KitchenDirectory directory;

    @Autowired
    Checklists checklists;

    @Autowired
    Runs runs;

    @Autowired
    TestClock clock;

    private String site;

    /** Opening runs on the 3rd, 5th and 4th (recorded in that order), one in November, and one with no freezer. */
    @BeforeEach
    void aWeekOfOpeningRuns() {
        clock.set("2027-01-05T07:30:00Z");
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        PartyRoleType chefType = fixtures.openingChef();
        String opening = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), List.of(new NewCheck("Freezer at or below -18C", "Check freezer"))).id();
        String closing = checklists.create(site, "Closing checks", LocalTime.of(21, 0), LocalTime.of(23, 0),
                chefType.name(), List.of(new NewCheck("Hand wash stocked", "Check hand wash"))).id();
        PartyIdentifier chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
        runs.record(opening, chef, readings("freezerTemp", -19), Instant.parse("2027-01-03T07:30:00Z"));
        runs.record(opening, chef, readings("freezerTemp", -12), Instant.parse("2027-01-05T07:30:00Z"));
        runs.record(opening, chef, readings("freezerTemp", -20.5), Instant.parse("2027-01-04T07:30:00Z"));
        runs.record(opening, chef, readings("freezerTemp", -18), Instant.parse("2026-11-20T07:30:00Z"));
        runs.record(closing, chef, readings("handWashStocked", true), Instant.parse("2027-01-04T21:30:00Z"));
    }

    @Test
    void freezerTemperaturesOldestFirst() {
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=freezerTemp", site)).hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$[*].date")
                            .asArray().containsExactly("2027-01-03", "2027-01-04", "2027-01-05");
                    assertThat(json).extractingPath("$[*].value").asArray().containsExactly(-19, -20.5, -12);
                });
    }

    @Test
    void aRangeOfDatesIncludesBothEnds() {
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=freezerTemp&from=2026-11-20&to=2027-01-03",
                site)).hasStatusOk().bodyJson().extractingPath("$[*].date").asArray()
                .containsExactly("2026-11-20", "2027-01-03");
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=freezerTemp&from=2027-01-04", site))
                .hasStatusOk().bodyJson().extractingPath("$[*].date").asArray()
                .containsExactly("2027-01-04", "2027-01-05");
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=freezerTemp&to=2027-01-03", site))
                .hasStatusOk().bodyJson().extractingPath("$[*].date").asArray().containsExactly("2027-01-03");
    }

    @Test
    void aReadingNoRunHasIsEmpty() {
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=oilTemp", site)).hasStatusOk()
                .bodyJson().extractingPath("$.length()").isEqualTo(0);
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=handWashStocked", site)).hasStatusOk()
                .bodyJson().extractingPath("$.length()").isEqualTo(0);
    }

    @Test
    void badQueriesAreRefused() {
        assertThat(mvc.get().uri("/api/kitchen/readings?site=nope&variable=freezerTemp"))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}&variable=freezerTemp&from=2027-01-05&to=2027-01-04",
                site)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("from 2027-01-05 is after to 2027-01-04");
        assertThat(mvc.get().uri("/api/kitchen/readings?site={site}", site)).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
