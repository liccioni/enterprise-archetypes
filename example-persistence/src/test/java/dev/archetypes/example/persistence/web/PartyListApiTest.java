package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The party list the back office's table reads: parties with their roles (Phase 14). */
@SpringBootTest
@AutoConfigureMockMvc
class PartyListApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String acme = "acme-" + suffix;
    private final String bob = "bob-" + suffix;
    private final String acmeName = "Acme Ltd " + suffix;
    private final String employee = "Employee-" + suffix;

    private MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @BeforeEach
    void acmeAndBob() {
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "ORGANIZATION", "name": "%s",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["1 Factory Lane"], "country": "GB", "uses": ["office"]},
                               {"kind": "EMAIL", "emailAddress": "hello@acme.example", "uses": ["sales"]}]}
                """.formatted(acme, acmeName))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "PERSON", "givenName": "Bob", "familyName": "Jones %s",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "country": "GB", "uses": ["home"]}]}
                """.formatted(bob, suffix))).hasStatus(HttpStatus.CREATED);
    }

    private void bobIsAnEmployee() {
        assertThat(post("/api/role-types", """
                {"name": "%s", "description": "works for an employer", "playedBy": ["PERSON"]}
                """.formatted(employee))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties/" + bob + "/roles", "{\"type\": \"%s\"}".formatted(employee)))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void allPartiesWithTheirRoles() {
        bobIsAnEmployee();

        MvcTestResult result = mvc.get().uri("/api/parties").exchange();

        assertThat(result).hasStatusOk().bodyJson().satisfies(json -> {
            List<String> names = JsonPath.read(result.getResponse().getContentAsString(), "$[*].name");
            assertThat(names).contains(acmeName, "Bob Jones " + suffix)
                    .isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
            assertThat(json).extractingPath("$[?(@.id == '%s')].roles".formatted(bob))
                    .isEqualTo(List.of(List.of(employee)));
        });
    }

    @Test
    void aPartyShowsItsAddresses() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName)).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$[0].addresses[1].kind").isEqualTo("EMAIL");
                    assertThat(json).extractingPath("$[0].addresses[1].text").isEqualTo("hello@acme.example");
                });
    }

    @Test
    void partiesMatchingText() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName.toUpperCase())).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.length()").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].name").isEqualTo(acmeName);
                });
        assertThat(mvc.get().uri("/api/parties").param("q", "ACME LTD " + suffix.substring(0, 4))).hasStatusOk()
                .bodyJson().extractingPath("$[0].id").isEqualTo(acme);
    }

    @Test
    void textWithANameIsABadRequest() {
        assertThat(mvc.get().uri("/api/parties").param("q", "a").param("name", "Acme Ltd"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.get().uri("/api/parties").param("q", "a").param("registeredIdentifier", "1"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aPartyWithNoRolesHasAnEmptyList() {
        assertThat(mvc.get().uri("/api/parties").param("q", acmeName)).hasStatusOk()
                .bodyJson().extractingPath("$[0].roles").isEqualTo(List.of());
    }
}
