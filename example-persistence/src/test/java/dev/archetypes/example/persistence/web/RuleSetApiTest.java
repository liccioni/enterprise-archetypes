package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Saving, listing, reopening and deleting rule sets for the rule playground (Phase 13). */
@SpringBootTest
@AutoConfigureMockMvc
class RuleSetApiTest {

    private static final String VOLUME_ID = "6f1d2c3a-0001-4000-8000-000000000001";

    @Autowired
    MockMvcTester mvc;

    private final String name = "mine-" + UUID.randomUUID().toString().substring(0, 8);

    private static String body(String name, String condition) {
        return """
                {"ruleSet": {"name": "%s", "rules": [{"name": "r", "terms": [
                  {"type": "proposition", "name": "%s"}]}], "ruleOverrides": []}}
                """.formatted(name, condition);
    }

    private MvcTestResult send(String method, String path, String json) {
        var request = switch (method) {
            case "POST" -> mvc.post();
            case "PUT" -> mvc.put();
            default -> throw new IllegalArgumentException(method);
        };
        return request.uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private String create(String name) {
        MvcTestResult result = send("POST", "/api/rule-sets", body(name, "isMember"));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return result.getResponse().getHeader("Location").replaceAll(".*/", "");
    }

    @Test
    void listsTheSeededExamples() {
        assertThat(mvc.get().uri("/api/rule-sets")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$[?(@.name == 'volume discount')].id").asArray().containsExactly(VOLUME_ID);
            assertThat(json).extractingPath("$[?(@.name == 'weekday member')].savedAt").asArray().hasSize(1);
            assertThat(json).doesNotHavePath("$[0].ruleSet");
        });
    }

    @Test
    void opensASavedRuleSet() {
        assertThat(mvc.get().uri("/api/rule-sets/{id}", VOLUME_ID)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.id").isEqualTo(VOLUME_ID);
            assertThat(json).extractingPath("$.name").isEqualTo("volume discount");
            assertThat(json).extractingPath("$.ruleSet.rules[0].name").isEqualTo("tenOrMore");
            assertThat(json).extractingPath("$.ruleSet.rules[0].terms[1].value").isEqualTo("10");
        });
        assertThat(mvc.get().uri("/api/rule-sets/{id}", "nope")).hasStatus(HttpStatus.NOT_FOUND).bodyJson()
                .extractingPath("$.detail").isEqualTo("no rule set nope");
    }

    @Test
    void savesAndReopensARuleSet() {
        String id = create(name);

        assertThat(mvc.get().uri("/api/rule-sets/{id}", id)).hasStatusOk().bodyJson()
                .extractingPath("$.ruleSet.name").isEqualTo(name);
    }

    @Test
    void aTakenNameIsAConflict() {
        assertThat(send("POST", "/api/rule-sets", body("volume discount", "x"))).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("a rule set named volume discount is already saved");

        String id = create(name);
        assertThat(send("PUT", "/api/rule-sets/" + id, body("weekday member", "x"))).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void replacesARuleSet() {
        String id = create(name);

        assertThat(send("PUT", "/api/rule-sets/" + id, body(name + "-renamed", "isWeekend"))).hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.id").isEqualTo(id);
                    assertThat(json).extractingPath("$.name").isEqualTo(name + "-renamed");
                    assertThat(json).extractingPath("$.ruleSet.rules[0].terms[0].name").isEqualTo("isWeekend");
                });
        assertThat(send("PUT", "/api/rule-sets/nope", body("x", "y"))).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deletesARuleSet() {
        String id = create(name);

        assertThat(mvc.delete().uri("/api/rule-sets/{id}", id)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/rule-sets/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/rule-sets/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aBadRuleSetIsABadRequest() {
        assertThat(send("POST", "/api/rule-sets", "{}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("POST", "/api/rule-sets", "{\"ruleSet\": {\"name\": \"x\", \"rules\": []}}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }
}
