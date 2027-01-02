package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Kitchen checklists over HTTP: each check a responsibility of the role type, shown with its rule. */
@SpringBootTest
@AutoConfigureMockMvc
class ChecklistApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    @Autowired
    KitchenDirectory directory;

    private String site;
    private String chef;

    @BeforeEach
    void siteAndRoleType() {
        KitchenFixtures fixtures = new KitchenFixtures(parties, manager);
        site = directory.addSite(fixtures.organization("Harbour Kitchens Ltd"), fixtures.organization("Harbour Cafe"),
                ZoneId.of("Europe/London")).id();
        chef = fixtures.openingChef().name();
    }

    private MvcTestResult create(String name, String responsibility) {
        return mvc.post().uri("/api/kitchen/checklists").contentType(MediaType.APPLICATION_JSON).content("""
                {"site": "%s", "name": "%s", "windowStart": "07:00", "windowEnd": "09:00", "roleType": "%s",
                 "checks": [{"label": "Fridge at or below 5C", "responsibility": "Check fridge"},
                            {"label": "The other check", "responsibility": "%s"}]}
                """.formatted(site, name, chef, responsibility)).exchange();
    }

    @Test
    void createsAChecklistAndShowsEachCheckWithItsRule() throws Exception {
        MvcTestResult created = create("Opening checks", "Check freezer");
        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.site").isEqualTo(site);
            assertThat(json).extractingPath("$.name").isEqualTo("Opening checks");
            assertThat(json).extractingPath("$.windowStart").isEqualTo("07:00:00");
            assertThat(json).extractingPath("$.roleType").isEqualTo(chef);
        });
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        assertThat(created).hasHeader("Location", "http://localhost/api/kitchen/checklists/" + id);

        assertThat(mvc.get().uri("/api/kitchen/checklists/{id}", id)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.checks[0].position").isEqualTo(1);
            assertThat(json).extractingPath("$.checks[0].label").isEqualTo("Fridge at or below 5C");
            assertThat(json).extractingPath("$.checks[0].responsibility").isEqualTo("Check fridge");
            assertThat(json).extractingPath("$.checks[0].rule.name").isEqualTo("fridge cold");
            assertThat(json).extractingPath("$.checks[0].rule.rules[0].terms[0].name").isEqualTo("fridgeTemp");
            assertThat(json).extractingPath("$.checks[1].rule.name").isEqualTo("freezer cold");
        });
        assertThat(mvc.get().uri("/api/kitchen/sites/{id}", site)).hasStatusOk().bodyJson()
                .extractingPath("$.checklists[0].checks[1].responsibility").isEqualTo("Check freezer");
    }

    @Test
    void aDuplicateNameAtASiteConflicts() {
        create("Opening checks", "Check freezer");

        assertThat(create("Opening checks", "Check freezer")).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("the site already has a checklist named Opening checks");
    }

    @Test
    void aCheckForAResponsibilityTheRoleTypeLacksIsABadRequest() {
        assertThat(create("Opening checks", "Clean oven")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().contains("Clean oven");
    }

    @Test
    void anOverLongNameIsABadRequestNotAConflict() {
        assertThat(create("x".repeat(201), "Check freezer")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("name is longer than 200 characters");
    }

    @Test
    void anUnknownSiteOrChecklistIsNotFound() {
        site = "nowhere";
        assertThat(create("Opening checks", "Check freezer")).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no site nowhere");
        assertThat(mvc.get().uri("/api/kitchen/checklists/{id}", "nothing")).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no checklist nothing");
    }
}
