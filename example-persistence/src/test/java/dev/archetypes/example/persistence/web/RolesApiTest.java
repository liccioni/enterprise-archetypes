package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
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

/** Capabilities, roles, relationships and responsibilities over HTTP (Phase 11, §5.7–5.9). */
@SpringBootTest
@AutoConfigureMockMvc
class RolesApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String acme = "acme-" + suffix;
    private final String alice = "alice-" + suffix;
    private final String employee = "Employee-" + suffix;
    private final String employer = "Employer-" + suffix;
    private final String employment = "Employment-" + suffix;

    private MvcTestResult post(String path, String json, Object... vars) {
        return mvc.post().uri(path, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private MvcTestResult put(String path, String json, Object... vars) {
        return mvc.put().uri(path, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @BeforeEach
    void partiesAndTypes() {
        assertThat(post("/api/parties", "{\"id\": \"%s\", \"kind\": \"ORGANIZATION\", \"name\": \"Acme\"}"
                .formatted(acme))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties", "{\"id\": \"%s\", \"kind\": \"PERSON\", \"givenName\": \"Alice\", \"familyName\": \"Smith\"}"
                .formatted(alice))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/role-types", RoleTypeApiTest.employeeType(employee))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/role-types", RoleTypeApiTest.employerType(employer))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/relationship-types", """
                {"name": "%s", "allowed": [{"client": "%s", "supplier": "%s"}]}
                """.formatted(employment, employer, employee))).hasStatus(HttpStatus.CREATED);
    }

    private void capabilities(int age, int seniority) {
        assertThat(put("/api/parties/{id}/capabilities", "{\"age\": %d, \"seniority\": %d}".formatted(age, seniority),
                alice)).hasStatusOk();
    }

    private String role(String party, String type) throws Exception {
        MvcTestResult result = post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(type), party);
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void theEmploymentStory() throws Exception {
        capabilities(34, 5);
        assertThat(mvc.get().uri("/api/parties/{id}/capabilities", alice)).hasStatusOk().bodyJson()
                .extractingPath("$.age").isEqualTo(34);

        String employerRole = role(acme, employer);
        MvcTestResult given = post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(employee), alice);
        assertThat(given).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.party").isEqualTo(alice);
            assertThat(json).extractingPath("$.type").isEqualTo(employee);
            assertThat(json).extractingPath("$.responsibilities[0].name").isEqualTo("Keep timesheets");
            assertThat(json).extractingPath("$.responsibilities[0].mandatory").isEqualTo(true);
        });
        String employeeRole = JsonPath.read(given.getResponse().getContentAsString(), "$.id");

        assertThat(post("/api/relationships", """
                {"client": "%s", "supplier": "%s", "type": "%s"}
                """.formatted(employerRole, employeeRole, employment))).hasStatus(HttpStatus.CREATED)
                .bodyJson().extractingPath("$.type").isEqualTo(employment);

        assertThat(post("/api/roles/{id}/responsibilities", """
                {"name": "Review juniors", "validFrom": "2027-01-01T00:00:00Z", "signedBy": "%s",
                 "reason": "annual review"}
                """.formatted(acme), employeeRole)).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.name").isEqualTo("Review juniors");
                    assertThat(json).extractingPath("$.mandatory").isEqualTo(false);
                    assertThat(json).extractingPath("$.validFrom").isEqualTo("2027-01-01T00:00:00Z");
                    assertThat(json).extractingPath("$.signedBy").isEqualTo(acme);
                    assertThat(json).extractingPath("$.reason").isEqualTo("annual review");
                    assertThat(json).extractingPath("$.signedAt").isNotNull();
                });

        assertThat(mvc.get().uri("/api/roles/{id}/responsibilities", employeeRole)).hasStatusOk().bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("Keep timesheets", "Review juniors");
        assertThat(mvc.get().uri("/api/parties/{id}/roles", alice)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[0].responsibilities").asArray().hasSize(2);
            assertThat(json).extractingPath("$[0].relationships[0].client").isEqualTo(employerRole);
            assertThat(json).extractingPath("$[0].relationships[0].supplier").isEqualTo(employeeRole);
            assertThat(json).extractingPath("$[0].relationships[0].type").isEqualTo(employment);
        });

        assertThat(post("/api/roles/{id}/responsibilities/{name}/assessment", "{\"reviewsDone\": 4}", employeeRole,
                "Review juniors")).hasStatusOk().bodyJson().extractingPath("$.satisfied").isEqualTo(true);
        assertThat(post("/api/roles/{id}/responsibilities/{name}/assessment", "{\"reviewsDone\": 3}", employeeRole,
                "Review juniors")).hasStatusOk().bodyJson().extractingPath("$.satisfied").isEqualTo(false);
    }

    @Test
    void rolesOfAType() throws Exception {
        String bob = "bob-" + suffix;
        assertThat(post("/api/parties", "{\"id\": \"%s\", \"kind\": \"PERSON\", \"givenName\": \"Bob\", \"familyName\": \"Jones\"}"
                .formatted(bob))).hasStatus(HttpStatus.CREATED);
        capabilities(34, 5);
        assertThat(put("/api/parties/{id}/capabilities", "{\"age\": 40, \"seniority\": 5}", bob)).hasStatusOk();
        String aliceRole = role(alice, employee);
        String bobRole = role(bob, employee);
        role(acme, employer);

        assertThat(mvc.get().uri("/api/roles?type={type}", employee)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.length()").isEqualTo(2);
            assertThat(json).extractingPath("$[0].id").isEqualTo(aliceRole);
            assertThat(json).extractingPath("$[0].type").isEqualTo(employee);
            assertThat(json).extractingPath("$[0].partyId").isEqualTo(alice);
            assertThat(json).extractingPath("$[0].partyName").isEqualTo("Alice Smith");
            assertThat(json).extractingPath("$[1].id").isEqualTo(bobRole);
            assertThat(json).extractingPath("$[1].partyName").isEqualTo("Bob Jones");
        });
    }

    private void relate(String client, String supplier) {
        assertThat(post("/api/relationships", """
                {"client": "%s", "supplier": "%s", "type": "%s"}
                """.formatted(client, supplier, employment))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aPartysRelationshipsNewestFirst() throws Exception {
        String bob = "bob-" + suffix;
        assertThat(post("/api/parties", "{\"id\": \"%s\", \"kind\": \"PERSON\", \"givenName\": \"Bob\", \"familyName\": \"Jones\"}"
                .formatted(bob))).hasStatus(HttpStatus.CREATED);
        capabilities(34, 5);
        assertThat(put("/api/parties/{id}/capabilities", "{\"age\": 40, \"seniority\": 5}", bob)).hasStatusOk();
        String acmeRole = role(acme, employer);
        String aliceRole = role(alice, employee);
        String bobRole = role(bob, employee);
        relate(acmeRole, aliceRole);
        relate(acmeRole, bobRole);

        assertThat(mvc.get().uri("/api/parties/{id}/relationships", acme)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.length()").isEqualTo(2);
            assertThat(json).extractingPath("$[0].supplier.party").isEqualTo(bob);
            assertThat(json).extractingPath("$[1].supplier.party").isEqualTo(alice);
            assertThat(json).extractingPath("$[1].type").isEqualTo(employment);
            assertThat(json).extractingPath("$[1].client.role").isEqualTo(acmeRole);
            assertThat(json).extractingPath("$[1].client.roleType").isEqualTo(employer);
            assertThat(json).extractingPath("$[1].client.party").isEqualTo(acme);
            assertThat(json).extractingPath("$[1].client.partyName").isEqualTo("Acme");
            assertThat(json).extractingPath("$[1].supplier.role").isEqualTo(aliceRole);
            assertThat(json).extractingPath("$[1].supplier.roleType").isEqualTo(employee);
            assertThat(json).extractingPath("$[1].supplier.partyName").isEqualTo("Alice Smith");
            assertThat(json).extractingPath("$[1].validFrom").isNull();
            assertThat(json).extractingPath("$[1].validTo").isNull();
        });
        String body = mvc.get().uri("/api/parties/{id}/relationships", acme).exchange().getResponse()
                .getContentAsString();
        String newest = JsonPath.read(body, "$[0].id");
        String oldest = JsonPath.read(body, "$[1].id");
        assertThat(newest).isNotEqualTo(oldest);

        assertThat(mvc.get().uri("/api/parties/{id}/relationships", alice)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.length()").isEqualTo(1);
            assertThat(json).extractingPath("$[0].id").asString().isEqualTo(oldest);
            assertThat(json).extractingPath("$[0].client.party").isEqualTo(acme);
        });
    }

    @Test
    void aPartyWithBothSidesOfARelationshipListsItOnce() throws Exception {
        String manages = "Manages-" + suffix;
        assertThat(post("/api/relationship-types", """
                {"name": "%s", "allowed": [{"client": "%s", "supplier": "%s"}]}
                """.formatted(manages, employer, employer))).hasStatus(HttpStatus.CREATED);
        String parent = role(acme, employer);
        String division = role(acme, employer);
        assertThat(post("/api/relationships", """
                {"client": "%s", "supplier": "%s", "type": "%s"}
                """.formatted(parent, division, manages))).hasStatus(HttpStatus.CREATED);

        assertThat(mvc.get().uri("/api/parties/{id}/relationships", acme)).hasStatusOk().bodyJson()
                .extractingPath("$[*].type").asArray().containsExactly(manages);
    }

    @Test
    void aPartyWithNoRelationshipsHasNone() throws Exception {
        role(acme, employer);

        assertThat(mvc.get().uri("/api/parties/{id}/relationships", acme)).hasStatusOk().bodyJson()
                .extractingPath("$.length()").isEqualTo(0);
        assertThat(mvc.get().uri("/api/parties/{id}/relationships", alice)).hasStatusOk().bodyJson()
                .extractingPath("$.length()").isEqualTo(0);
    }

    @Test
    void rolesOfAnUnknownTypeAreNone() {
        assertThat(mvc.get().uri("/api/roles?type={type}", "Astronaut-" + suffix)).hasStatusOk().bodyJson()
                .extractingPath("$.length()").isEqualTo(0);
    }

    @Test
    void aTypeIsRequired() {
        assertThat(mvc.get().uri("/api/roles")).hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusals() throws Exception {
        assertThat(post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(employee), alice))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail")
                .isEqualTo("rule can't be checked: no fact 'age'");
        capabilities(16, 5);
        assertThat(post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(employee), alice))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString().startsWith("§5.7");
        capabilities(34, 2);
        String role = role(alice, employee);

        assertThat(post("/api/roles/{id}/responsibilities", "{\"name\": \"Review juniors\"}", role))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString().startsWith("§5.8");
        assertThat(post("/api/roles/{id}/responsibilities", "{\"name\": \"Fly planes\"}", role))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString().contains("Fly planes");
        capabilities(34, 5);
        assertThat(post("/api/roles/{id}/responsibilities", "{\"name\": \"Review juniors\"}", role))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/roles/{id}/responsibilities", "{\"name\": \"Review juniors\"}", role))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                .contains("already has responsibility Review juniors");
        assertThat(post("/api/roles/{id}/responsibilities", "{}", role))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").isEqualTo("name is required");
        assertThat(post("/api/roles/{id}/responsibilities/{name}/assessment", "{}", role, "Review juniors"))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail")
                .isEqualTo("rule can't be checked: no fact 'reviewsDone'");
    }

    @Test
    void aResponsibilityIsSignedByAPartyThatExists() throws Exception {
        capabilities(34, 5);
        String role = role(alice, employee);

        assertThat(post("/api/roles/{id}/responsibilities", """
                {"name": "Review juniors", "reason": "annual review"}
                """, role)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("a reason needs signedBy");
        assertThat(post("/api/roles/{id}/responsibilities", """
                {"name": "Review juniors", "signedBy": "nobody-%s"}
                """.formatted(suffix), role)).hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.detail")
                .isEqualTo("no party nobody-" + suffix);
    }

    @Test
    void unknownThingsAreNotFound() {
        assertThat(post("/api/parties/{id}/roles", "{\"type\": \"Pilot-%s\"}".formatted(suffix), alice))
                .hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.detail").isEqualTo("no role type Pilot-" + suffix);
        assertThat(post("/api/parties/{id}/roles", "{\"type\": \"%s\"}".formatted(employer), "nobody-" + suffix))
                .hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.detail").isEqualTo("no party nobody-" + suffix);
        assertThat(mvc.get().uri("/api/parties/{id}/capabilities", "nobody-" + suffix)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/parties/{id}/roles", "nobody-" + suffix)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/parties/{id}/relationships", "nobody-" + suffix))
                .hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.detail")
                .isEqualTo("no party nobody-" + suffix);
        assertThat(mvc.get().uri("/api/roles/{id}/responsibilities", "nobody")).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no role nobody");
        assertThat(post("/api/relationships", "{\"client\": \"x\", \"supplier\": \"y\", \"type\": \"%s\"}"
                .formatted(employment))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/relationships", "{\"client\": \"x\", \"supplier\": \"y\", \"type\": \"Marriage-%s\"}"
                .formatted(suffix))).hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.detail")
                .isEqualTo("no relationship type Marriage-" + suffix);
        assertThat(post("/api/roles/{id}/responsibilities/{name}/assessment", "{}", "nobody", "Review juniors"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void badCapabilitiesAndRequestsAreBadRequests() {
        assertThat(put("/api/parties/{id}/capabilities", "{\"skill\": \"high\"}", alice))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("fact skill must be a number, true/false or an ISO date-time");
        assertThat(post("/api/parties/{id}/roles", "{}", alice)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("type is required");
        assertThat(post("/api/relationships", "{\"supplier\": \"y\", \"type\": \"%s\"}".formatted(employment)))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").isEqualTo("client is required");
    }

    @Test
    void aResponsibilityWithNoConditionsCantBeAssessed() throws Exception {
        String vague = "Helper-" + suffix;
        assertThat(post("/api/role-types", """
                {"name": "%s", "playedBy": ["PERSON"], "mandatory": [{"name": "Be helpful"}]}
                """.formatted(vague))).hasStatus(HttpStatus.CREATED);
        String role = role(alice, vague);

        assertThat(post("/api/roles/{id}/responsibilities/{name}/assessment", "{}", role, "Be helpful"))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail").asString()
                .contains("can't be assessed");
    }
}
