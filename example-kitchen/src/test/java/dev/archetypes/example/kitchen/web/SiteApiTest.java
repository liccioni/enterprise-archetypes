package dev.archetypes.example.kitchen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.archetypes.example.kitchen.KitchenFixtures;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Kitchen sites and their staff over HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
class SiteApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyManager parties;

    @Autowired
    PartyRelationshipManager manager;

    private KitchenFixtures fixtures;
    private PartyIdentifier harbour;
    private PartyIdentifier cafe;

    @BeforeEach
    void parties() {
        fixtures = new KitchenFixtures(parties, manager);
        harbour = fixtures.organization("Harbour Kitchens Ltd");
        cafe = fixtures.organization("Harbour Cafe");
    }

    private MvcTestResult post(String path, String json, Object... vars) {
        return mvc.post().uri(path, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private String site(PartyIdentifier organization) throws Exception {
        MvcTestResult result = post("/api/kitchen/sites", """
                {"business": "%s", "organization": "%s", "timeZone": "Europe/London"}
                """.formatted(harbour.identifier(), organization.identifier()));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void createsListsAndShowsASiteWithItsStaff() throws Exception {
        MvcTestResult created = post("/api/kitchen/sites", """
                {"business": "%s", "organization": "%s", "timeZone": "Europe/London"}
                """.formatted(harbour.identifier(), cafe.identifier()));
        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.party").isEqualTo(cafe.identifier());
            assertThat(json).extractingPath("$.name").isEqualTo("Harbour Cafe " + fixtures.suffix);
            assertThat(json).extractingPath("$.business").isEqualTo(harbour.identifier());
            assertThat(json).extractingPath("$.businessName").isEqualTo("Harbour Kitchens Ltd " + fixtures.suffix);
            assertThat(json).extractingPath("$.timeZone").isEqualTo("Europe/London");
            assertThat(json).extractingPath("$.staff").asArray().isEmpty();
            assertThat(json).extractingPath("$.checklists").asArray().isEmpty();
        });
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        assertThat(created).hasHeader("Location", "http://localhost/api/kitchen/sites/" + id);

        PartyIdentifier sam = fixtures.person("Sam", "Okafor");
        manager.assignRole(sam, fixtures.openingChef());
        assertThat(post("/api/kitchen/sites/{id}/staff", "{\"party\": \"%s\"}".formatted(sam.identifier()), id))
                .hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.party").isEqualTo(sam.identifier());
                    assertThat(json).extractingPath("$.roles").asArray()
                            .containsExactly("Kitchen staff", "Opening chef " + fixtures.suffix);
                });

        assertThat(mvc.get().uri("/api/kitchen/sites")).hasStatusOk().bodyJson()
                .extractingPath("$[?(@.id == '%s')].name".formatted(id)).asArray()
                .containsExactly("Harbour Cafe " + fixtures.suffix);
        assertThat(mvc.get().uri("/api/kitchen/sites/{id}", id)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.id").isEqualTo(id);
            assertThat(json).extractingPath("$.staff[0].name").isEqualTo("Sam Okafor " + fixtures.suffix);
            assertThat(json).extractingPath("$.staff[0].roles[1]").isEqualTo("Opening chef " + fixtures.suffix);
        });
    }

    @Test
    void anUnknownSiteIsNotFound() {
        assertThat(mvc.get().uri("/api/kitchen/sites/{id}", "nowhere")).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no site nowhere");
        assertThat(post("/api/kitchen/sites/{id}/staff", "{\"party\": \"%s\"}".formatted(cafe.identifier()),
                "nowhere")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void anOrganizationIsOneSite() throws Exception {
        site(cafe);

        assertThat(post("/api/kitchen/sites", """
                {"business": "%s", "organization": "%s", "timeZone": "Europe/London"}
                """.formatted(harbour.identifier(), cafe.identifier()))).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").asString().contains("already a kitchen site");
    }

    @Test
    void badSitesAreBadRequests() throws Exception {
        assertThat(post("/api/kitchen/sites", """
                {"business": "%s", "organization": "%s", "timeZone": "Mars/Olympus"}
                """.formatted(harbour.identifier(), cafe.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("no time zone Mars/Olympus");
        assertThat(post("/api/kitchen/sites", "{\"organization\": \"%s\", \"timeZone\": \"UTC\"}"
                .formatted(cafe.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("business is required");
        assertThat(post("/api/kitchen/sites", "{\"business\": \"%s\", \"timeZone\": \"UTC\"}"
                .formatted(harbour.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("organization is required");
        assertThat(post("/api/kitchen/sites", "{\"business\": \"%s\", \"organization\": \"%s\"}"
                .formatted(harbour.identifier(), cafe.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("timeZone is required");
        assertThat(post("/api/kitchen/sites", """
                {"business": "%s", "organization": "nobody", "timeZone": "UTC"}
                """.formatted(harbour.identifier()))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("no party nobody");

        String id = site(cafe);
        assertThat(post("/api/kitchen/sites/{id}/staff", "{}", id)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("party is required");
    }
}
