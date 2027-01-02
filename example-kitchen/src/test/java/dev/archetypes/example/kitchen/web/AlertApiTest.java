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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Listing and resolving alerts over HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
class AlertApiTest {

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

    private KitchenFixtures fixtures;
    private String site;
    private String run;
    private PartyIdentifier chef;

    @BeforeEach
    void aWarmFreezer() {
        clock.set("2027-01-05T07:30:00Z");
        fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        PartyRoleType chefType = fixtures.openingChef();
        String checklist = checklists.create(site, "Opening checks", LocalTime.of(7, 0), LocalTime.of(9, 0),
                chefType.name(), List.of(new NewCheck("Freezer at or below -18C", "Check freezer"))).id();
        chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
        run = runs.record(checklist, chef, readings("freezerTemp", -12)).id();
    }

    private String alertId() throws Exception {
        return com.jayway.jsonpath.JsonPath.read(mvc.get().uri("/api/kitchen/alerts?site={site}", site).exchange()
                .getResponse().getContentAsString(), "$[0].id");
    }

    private MvcTestResult resolve(String alert, String body) {
        return mvc.post().uri("/api/kitchen/alerts/{id}/resolve", alert).contentType(MediaType.APPLICATION_JSON)
                .content(body).exchange();
    }

    @Test
    void listsASitesAlerts() {
        assertThat(mvc.get().uri("/api/kitchen/alerts?site={site}&open=true", site)).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.length()").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].kind").isEqualTo("FAILED_CHECK");
                    assertThat(json).extractingPath("$[0].run").isEqualTo(run);
                    assertThat(json).extractingPath("$[0].open").isEqualTo(true);
                    assertThat(json).extractingPath("$[0].note").isEqualTo("Failed: Freezer at or below -18C");
                    assertThat(json).extractingPath("$[0].failedChecks[0]").isEqualTo("Freezer at or below -18C");
                    assertThat(json).extractingPath("$[0].businessDate").isEqualTo("2027-01-05");
                });
        assertThat(mvc.get().uri("/api/kitchen/alerts?open=false")).hasStatusOk();
        assertThat(mvc.get().uri("/api/kitchen/alerts")).hasStatusOk();
    }

    @Test
    void anUnknownSiteIsNotFound() {
        assertThat(mvc.get().uri("/api/kitchen/alerts?site=nope")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void resolvesAnAlertOnce() throws Exception {
        String alert = alertId();
        String body = """
                {"party": "%s", "note": "door seal replaced"}""".formatted(chef.identifier());

        assertThat(resolve(alert, body)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.open").isEqualTo(false);
            assertThat(json).extractingPath("$.note").isEqualTo("door seal replaced");
            assertThat(json).extractingPath("$.resolvedBy").isEqualTo(chef.identifier());
            assertThat(json).extractingPath("$.resolvedByName").isEqualTo("Sam Okafor " + fixtures.suffix);
        });
        assertThat(resolve(alert, body)).hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.get().uri("/api/kitchen/alerts?site={site}&open=true", site)).hasStatusOk().bodyJson()
                .extractingPath("$.length()").isEqualTo(0);
    }

    @Test
    void aResolutionNeedsANoteAndAParty() throws Exception {
        String alert = alertId();

        assertThat(resolve(alert, """
                {"party": "%s", "note": " "}""".formatted(chef.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("note is required");
        assertThat(resolve(alert, """
                {"note": "fixed"}""")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("party is required");
        assertThat(resolve(alert, """
                {"party": "ghost", "note": "fixed"}""")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(resolve(alert, """
                {"party": "%s", "note": "%s"}""".formatted(chef.identifier(), "x".repeat(2001))))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anUnknownAlertIsNotFound() {
        assertThat(resolve("nope", """
                {"party": "%s", "note": "fixed"}""".formatted(chef.identifier()))).hasStatus(HttpStatus.NOT_FOUND);
    }
}
