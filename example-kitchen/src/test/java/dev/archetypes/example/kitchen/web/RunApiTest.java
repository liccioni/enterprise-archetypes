package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.example.kitchen.TestClock;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Recording runs and signing them off over HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
class RunApiTest {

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
    TestClock clock;

    private KitchenFixtures fixtures;
    private String checklist;
    private PartyIdentifier chef;

    @BeforeEach
    void anOpeningChecklistAndAChef() throws Exception {
        clock.set("2027-01-05T07:30:00Z");
        fixtures = new KitchenFixtures(parties, manager);
        String site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"),
                fixtures.organization("Harbour Cafe"), ZoneId.of("Europe/London")).id();
        PartyRoleType chefType = fixtures.openingChef();
        MvcTestResult created = mvc.post().uri("/api/kitchen/checklists").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"site": "%s", "name": "Opening checks", "windowStart": "07:00", "windowEnd": "09:00",
                         "roleType": "%s",
                         "checks": [{"label": "Fridge at or below 5C", "responsibility": "Check fridge"},
                                    {"label": "Freezer at or below -18C", "responsibility": "Check freezer"},
                                    {"label": "Hand wash stocked", "responsibility": "Check hand wash"}]}
                        """.formatted(site, chefType.name())).exchange();
        checklist = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        chef = fixtures.person("Sam", "Okafor");
        directory.employ(site, chef);
        manager.assignRole(chef, chefType);
    }

    private MvcTestResult record(PartyIdentifier recorder, String readings) {
        return mvc.post().uri("/api/kitchen/checklists/{id}/runs", checklist).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recordedBy": "%s", "readings": %s}
                        """.formatted(recorder.identifier(), readings)).exchange();
    }

    private MvcTestResult recordWarmFreezer() {
        return record(chef, """
                {"fridgeTemp": 3, "freezerTemp": -12, "handWashStocked": true}""");
    }

    private MvcTestResult signOff(String run, PartyIdentifier party) {
        return mvc.post().uri("/api/kitchen/runs/{id}/sign-off", run).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"party": "%s"}""".formatted(party.identifier())).exchange();
    }

    private static String id(MvcTestResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void recordsARunAndShowsEachChecksResult() throws Exception {
        MvcTestResult created = recordWarmFreezer();

        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.checklist").isEqualTo(checklist);
            assertThat(json).extractingPath("$.businessDate").isEqualTo("2027-01-05");
            assertThat(json).extractingPath("$.recordedBy").isEqualTo(chef.identifier());
            assertThat(json).extractingPath("$.late").isEqualTo(false);
            assertThat(json).extractingPath("$.readings.freezerTemp").isEqualTo(-12);
            assertThat(json).extractingPath("$.readings.handWashStocked").isEqualTo(true);
            assertThat(json).extractingPath("$.checks[1].label").isEqualTo("Freezer at or below -18C");
            assertThat(json).extractingPath("$.checks[1].passed").isEqualTo(false);
            assertThat(json).extractingPath("$.checks[1].explanation.result").isEqualTo(false);
            assertThat(json).extractingPath("$.checks[0].passed").isEqualTo(true);
        });
        String run = id(created);
        assertThat(created).hasHeader("Location", "http://localhost/api/kitchen/runs/" + run);

        assertThat(mvc.get().uri("/api/kitchen/runs/{id}", run)).hasStatusOk().bodyJson()
                .extractingPath("$.checks[1].explanation.rules[0].name").isEqualTo("freezer cold");
        assertThat(mvc.get().uri("/api/kitchen/checklists/{id}/runs", checklist)).hasStatusOk().bodyJson()
                .extractingPath("$[*].id").asArray().containsExactly(run);
    }

    @Test
    void aMissingReadingIsAFailedCheckNotABadRequest() {
        assertThat(record(chef, """
                {"fridgeTemp": 3, "freezerTemp": -20}""")).hasStatus(HttpStatus.CREATED).bodyJson()
                .extractingPath("$.checks[2].explanation.missing").isEqualTo("handWashStocked");
    }

    @Test
    void aNonNumericReadingIsABadRequest() {
        assertThat(record(chef, """
                {"freezerTemp": "cold"}""")).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                .extractingPath("$.detail").asString().contains("freezerTemp");
    }

    @Test
    void aRecorderWhoDoesntWorkThereIsABadRequest() {
        assertThat(record(fixtures.person("Jo", "Reed"), "{}")).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                .extractingPath("$.detail").asString().contains("doesn't work at");
    }

    @Test
    void aSecondRunTheSameDayConflicts() {
        assertThat(recordWarmFreezer()).hasStatus(HttpStatus.CREATED);

        assertThat(recordWarmFreezer()).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void anUnknownChecklistOrRunIsNotFound() {
        assertThat(mvc.post().uri("/api/kitchen/checklists/nope/runs").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recordedBy": "%s", "readings": {}}""".formatted(chef.identifier())))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/kitchen/checklists/nope/runs")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/kitchen/runs/nope")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(signOff("nope", chef)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aRequestWithoutItsPartyIsABadRequest() throws Exception {
        assertThat(mvc.post().uri("/api/kitchen/checklists/{id}/runs", checklist)
                .contentType(MediaType.APPLICATION_JSON).content("{\"readings\": {}}"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("recordedBy is required");
        String run = id(recordWarmFreezer());
        assertThat(mvc.post().uri("/api/kitchen/runs/{id}/sign-off", run).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("party is required");
    }

    @Test
    void aTraineeIsToldTheRequirementWithTheLibrarysExplanation() throws Exception {
        String run = id(recordWarmFreezer());
        PartyIdentifier trainee = fixtures.person("Jo", "Reed");
        fixtures.foodSafetyLevel(trainee, 1);
        fixtures.kitchenManager();

        assertThat(signOff(run, trainee)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.detail").asString().contains("foodSafetyLevel");
            assertThat(json).extractingPath("$.explanation.result").isEqualTo(false);
        });
    }

    @Test
    void someoneWithoutTheResponsibilityIsABadRequest() throws Exception {
        String run = id(recordWarmFreezer());
        PartyIdentifier qualified = fixtures.person("Quinn", "Able");
        fixtures.foodSafetyLevel(qualified, 3);
        fixtures.kitchenManager();

        assertThat(signOff(run, qualified)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                .extractingPath("$.detail").asString().contains("Sign off food-safety log");
    }

    @Test
    void aManagerSignsOffAFailedRunOnce() throws Exception {
        String run = id(recordWarmFreezer());
        PartyIdentifier morgan = fixtures.qualifiedManager();

        assertThat(signOff(run, morgan)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.signedOffBy").isEqualTo(morgan.identifier());
            assertThat(json).extractingPath("$.signedOffAt").isEqualTo("2027-01-05T07:30:00Z");
        });
        assertThat(signOff(run, morgan)).hasStatus(HttpStatus.CONFLICT);
    }
}
