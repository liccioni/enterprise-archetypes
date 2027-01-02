package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Defining role and relationship types over HTTP (Phase 11, §5.6–5.8). */
@SpringBootTest
@AutoConfigureMockMvc
class RoleTypeApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String employee = "Employee-" + suffix;
    private final String employer = "Employer-" + suffix;

    private MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static String employeeType(String name) {
        return """
                {"name": "%s", "description": "works for an employer", "playedBy": ["PERSON"],
                 "requirements": {"name": "adult", "condition": "age >= 18"},
                 "mandatory": [{"name": "Keep timesheets", "description": "every Friday",
                                "conditions": {"name": "on time", "condition": "timesheetsLate = 0"}}],
                 "optional": [{"name": "Review juniors",
                               "conditions": {"name": "enough reviews", "condition": "reviewsDone >= 4"},
                               "requirements": {"name": "senior", "condition": "seniority >= 3"}}]}
                """.formatted(name);
    }

    static String employerType(String name) {
        return "{\"name\": \"%s\", \"playedBy\": [\"ORGANIZATION\"]}".formatted(name);
    }

    @Test
    void definesARoleTypeWithResponsibilities() {
        assertThat(post("/api/role-types", employeeType(employee))).hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/role-types/" + employee);

        assertThat(mvc.get().uri("/api/role-types/{name}", employee)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.name").isEqualTo(employee);
            assertThat(json).extractingPath("$.playedBy[0]").isEqualTo("PERSON");
            assertThat(json).extractingPath("$.requirements.name").isEqualTo("adult");
            assertThat(json).extractingPath("$.mandatory[0].name").isEqualTo("Keep timesheets");
            assertThat(json).extractingPath("$.mandatory[0].description").isEqualTo("every Friday");
            assertThat(json).extractingPath("$.mandatory[0].conditions.name").isEqualTo("on time");
            assertThat(json).extractingPath("$.optional[0].requirements.rules[0].name").isEqualTo("senior");
        });
    }

    @Test
    void aRoleTypeIsDefinedOnce() {
        post("/api/role-types", employeeType(employee));

        assertThat(post("/api/role-types", employeeType(employee))).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("role type %s is already defined".formatted(employee));
    }

    @Test
    void badRoleTypesAreBadRequests() {
        assertThat(post("/api/role-types", "{\"playedBy\": [\"PERSON\"]}")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("name is required");
        assertThat(post("/api/role-types", "{\"name\": \"%s\"}".formatted(employee)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("playedBy is required");
        assertThat(post("/api/role-types", """
                {"name": "%s", "playedBy": ["PERSON"], "requirements": {"name": "adult", "condition": "age >>"}}
                """.formatted(employee))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().startsWith("§12.16");
        assertThat(post("/api/role-types", """
                {"name": "%s", "playedBy": ["PERSON"], "optional": [{"description": "nameless"}]}
                """.formatted(employee))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("optional[0].name is required");
        assertThat(post("/api/role-types", """
                {"name": "%s", "playedBy": ["PERSON"], "requirements": {"condition": "age >= 18"}}
                """.formatted(employee))).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("requirements.name is required");
    }

    @Test
    void anUnknownRoleTypeIsNotFound() {
        assertThat(mvc.get().uri("/api/role-types/{name}", "Pilot-" + suffix)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no role type Pilot-" + suffix);
    }

    @Test
    void definesARelationshipType() {
        post("/api/role-types", employeeType(employee));
        post("/api/role-types", employerType(employer));
        String employment = "Employment-" + suffix;

        assertThat(post("/api/relationship-types", """
                {"name": "%s", "description": "a job", "allowed": [{"client": "%s", "supplier": "%s"}],
                 "requirements": {"name": "signed", "condition": "contractSigned"}}
                """.formatted(employment, employer, employee))).hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/relationship-types/" + employment);

        assertThat(mvc.get().uri("/api/relationship-types/{name}", employment)).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.allowed[0].client").isEqualTo(employer);
                    assertThat(json).extractingPath("$.allowed[0].supplier").isEqualTo(employee);
                    assertThat(json).extractingPath("$.requirements.name").isEqualTo("signed");
                });
        assertThat(post("/api/relationship-types", """
                {"name": "%s", "allowed": [{"client": "%s", "supplier": "%s"}]}
                """.formatted(employment, employer, employee))).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail")
                .isEqualTo("relationship type %s is already defined".formatted(employment));
    }

    @Test
    void listsRoleTypesByName() {
        post("/api/role-types", employerType(employer));
        post("/api/role-types", employeeType(employee));

        assertThat(mvc.get().uri("/api/role-types")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[*].name").asArray()
                    .contains(employee, employer).isSortedAccordingTo(Comparator.comparing(Object::toString));
            assertThat(json).extractingPath("$[?(@.name == '%s')].playedBy[0]".formatted(employee)).asArray()
                    .containsExactly("PERSON");
            assertThat(json).extractingPath("$[?(@.name == '%s')].mandatory[0].conditions.name".formatted(employee))
                    .asArray().containsExactly("on time");
        });
    }

    @Test
    void listsRelationshipTypesByName() {
        post("/api/role-types", employeeType(employee));
        post("/api/role-types", employerType(employer));
        String employment = "Employment-" + suffix;
        String apprenticeship = "Apprenticeship-" + suffix;
        for (String name : List.of(employment, apprenticeship)) {
            assertThat(post("/api/relationship-types", """
                    {"name": "%s", "allowed": [{"client": "%s", "supplier": "%s"}]}
                    """.formatted(name, employer, employee))).hasStatus(HttpStatus.CREATED);
        }

        assertThat(mvc.get().uri("/api/relationship-types")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[*].name").asArray()
                    .contains(apprenticeship, employment).isSortedAccordingTo(Comparator.comparing(Object::toString));
            assertThat(json).extractingPath("$[?(@.name == '%s')].allowed[0].supplier".formatted(employment))
                    .asArray().containsExactly(employee);
        });
    }

    @Test
    void aRelationshipTypeNeedsKnownRoleTypes() {
        post("/api/role-types", employerType(employer));

        assertThat(post("/api/relationship-types", """
                {"name": "Flying-%s", "allowed": [{"client": "%s", "supplier": "Pilot-%1$s"}]}
                """.formatted(suffix, employer))).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no role type Pilot-" + suffix);
        assertThat(mvc.get().uri("/api/relationship-types/{name}", "Flying-" + suffix))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/relationship-types", "{\"name\": \"Flying-%s\"}".formatted(suffix)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("allowed is required");
    }
}
