package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Parsing and evaluating rules for the rule playground (Phase 13, ch 12). */
@SpringBootTest
@AutoConfigureMockMvc
class RuleApiTest {

    @Autowired
    MockMvcTester mvc;

    private MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static final String WEEKDAY_MEMBER = """
            {"name": "weekday member", "rules": [
              {"name": "member", "terms": [{"type": "proposition", "name": "isMember"},
                {"type": "proposition", "name": "isWeekend"}, {"type": "operator", "operator": "NOT"},
                {"type": "operator", "operator": "AND"}]},
              {"name": "early", "terms": [{"type": "variable", "name": "orderDate"},
                {"type": "date", "value": "2027-01-01T00:00:00Z"}, {"type": "operator", "operator": "LESS_THAN"}]}],
             "ruleOverrides": %s}
            """;

    static final String OVERRIDE = """
            [{"ruleName": "member", "override": true, "why": "trial week", "when": "2026-12-23T09:00:00Z",
              "raisedBy": {"partyIdentifier": "clerk", "when": "2026-12-23T09:00:00Z"}, "authorizedBy": []}]
            """;

    static String context(String elements) {
        return "{\"name\": \"playground\", \"elements\": [" + elements + "], \"ruleOverrides\": []}";
    }

    static final String FACTS = context("""
            {"type": "proposition", "name": "isMember", "value": true},
            {"type": "proposition", "name": "isWeekend", "value": false},
            {"type": "date", "name": "orderDate", "value": "2027-02-01T00:00:00Z"}""");

    @Test
    void parsesARule() {
        assertThat(post("/api/rules/parse", "{\"name\": \"r\", \"condition\": \"isMember AND quantityOrdered >= 10\"}"))
                .hasStatusOk().bodyJson().isEqualTo("""
                        {"name": "r", "terms": [{"type": "proposition", "name": "isMember"},
                          {"type": "variable", "name": "quantityOrdered"}, {"type": "number", "value": "10"},
                          {"type": "operator", "operator": "GREATER_THAN_OR_EQUAL_TO"},
                          {"type": "operator", "operator": "AND"}]}
                        """, JsonCompareMode.STRICT);
    }

    /** The texts the page's ruleText writes, printed by src/test/js/rule-blocks.check.mjs, read back to its terms. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            isMember AND NOT isWeekend | P:isMember P:isWeekend O:NOT O:AND
            (a OR b) XOR c | P:a P:b O:OR P:c O:XOR
            NOT (a AND (b OR c)) | P:a P:b P:c O:OR O:AND O:NOT
            q = -2.50 | V:q N:-2.50 O:EQUAL_TO
            q != 10 AND q > 1 | V:q N:10 O:NOT_EQUAL_TO V:q N:1 O:GREATER_THAN O:AND
            10 < 5 | N:10 N:5 O:LESS_THAN
            d >= @2027-01-01T00:00:00Z OR q <= 3 | V:d D:2027-01-01T00:00:00Z O:GREATER_THAN_OR_EQUAL_TO V:q N:3 O:LESS_THAN_OR_EQUAL_TO O:OR
            """)
    void parsesWhatThePageWrites(String text, String expected) {
        StringBuilder terms = new StringBuilder();
        for (String term : expected.split(" ")) {
            String kind = term.substring(0, 1);
            String value = term.substring(2);
            terms.append(terms.isEmpty() ? "" : ",").append(switch (kind) {
                case "P" -> "{\"type\":\"proposition\",\"name\":\"" + value + "\"}";
                case "V" -> "{\"type\":\"variable\",\"name\":\"" + value + "\"}";
                case "N" -> "{\"type\":\"number\",\"value\":\"" + value + "\"}";
                case "D" -> "{\"type\":\"date\",\"value\":\"" + value + "\"}";
                default -> "{\"type\":\"operator\",\"operator\":\"" + value + "\"}";
            });
        }
        assertThat(post("/api/rules/parse", "{\"name\": \"r\", \"condition\": \"" + text + "\"}")).hasStatusOk()
                .bodyJson().isEqualTo("{\"name\": \"r\", \"terms\": [" + terms + "]}", JsonCompareMode.STRICT);
    }

    @Test
    void aSyntaxErrorNamesItsColumn() {
        assertThat(post("/api/rules/parse", "{\"name\": \"r\", \"condition\": \"isMember AND\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.column").isEqualTo(13);
                    assertThat(json).extractingPath("$.detail").asString().contains("column 13");
                });
    }

    @Test
    void aMissingNameOrConditionIsABadRequest() {
        assertThat(post("/api/rules/parse", "{\"condition\": \"isMember\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/rules/parse", "{\"name\": \"r\"}")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aTypeErrorIsABadRequest() {
        String terms = """
                {"ruleSet": {"name": "s", "rules": [{"name": "r", "terms": [{"type": "proposition", "name": "a"},
                  {"type": "number", "value": "1"}, {"type": "operator", "operator": "AND"}]}]},
                 "context": %s}
                """.formatted(context(""));
        assertThat(post("/api/rules/evaluate", terms)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                .extractingPath("$.detail").asString().contains("AND at position 3");
    }

    @Test
    void evaluatesWithSteps() {
        String request = "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted("[]") + ", \"context\": " + FACTS + "}";
        assertThat(post("/api/rules/evaluate", request)).hasStatusOk().bodyJson().isEqualTo("""
                {"result": false, "rules": [
                  {"name": "member", "value": true, "override": null, "steps": [
                    {"position": 1, "value": true}, {"position": 2, "value": false},
                    {"position": 3, "value": true}, {"position": 4, "value": true}]},
                  {"name": "early", "value": false, "override": null, "steps": [
                    {"position": 1, "value": "2027-02-01T00:00:00Z"}, {"position": 2, "value": "2027-01-01T00:00:00Z"},
                    {"position": 3, "value": false}]}]}
                """, JsonCompareMode.STRICT);
    }

    @Test
    void numbersKeepTheirScale() {
        String request = """
                {"ruleSet": {"name": "s", "rules": [{"name": "r", "terms": [{"type": "variable", "name": "q"},
                  {"type": "number", "value": "10.50"}, {"type": "operator", "operator": "GREATER_THAN"}]}]},
                 "context": %s}
                """.formatted(context("{\"type\": \"number\", \"name\": \"q\", \"value\": \"12.0\"}"));
        assertThat(post("/api/rules/evaluate", request)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.rules[0].steps[0].value").isEqualTo("12.0");
            assertThat(json).extractingPath("$.rules[0].steps[1].value").isEqualTo("10.50");
            assertThat(json).extractingPath("$.result").isEqualTo(true);
        });
    }

    @Test
    void anOverriddenRuleHasNoSteps() {
        String noMemberFacts = context("{\"type\": \"date\", \"name\": \"orderDate\", \"value\": \"2026-12-24T00:00:00Z\"}");
        String request = "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted(OVERRIDE) + ", \"context\": " + noMemberFacts
                + "}";
        assertThat(post("/api/rules/evaluate", request)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.result").isEqualTo(true);
            assertThat(json).extractingPath("$.rules[0].value").isEqualTo(true);
            assertThat(json).extractingPath("$.rules[0].override.why").isEqualTo("trial week");
            assertThat(json).extractingPath("$.rules[0].override.raisedBy").isEqualTo("clerk");
            assertThat(json).extractingPath("$.rules[0].steps").isNull();
        });
    }

    @Test
    void aMissingFactIsUnprocessable() {
        String request = "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted("[]") + ", \"context\": "
                + context("{\"type\": \"proposition\", \"name\": \"isMember\", \"value\": true}") + "}";
        assertThat(post("/api/rules/evaluate", request)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.fact").isEqualTo("isWeekend");
                    assertThat(json).extractingPath("$.detail").asString().contains("isWeekend");
                });
    }

    @Test
    void aBadDateIsABadRequest() {
        String badLiteral = WEEKDAY_MEMBER.formatted("[]").replace("\"2027-01-01T00:00:00Z\"", "\"2027-01-01\"");
        assertThat(post("/api/rules/evaluate", "{\"ruleSet\": " + badLiteral + ", \"context\": " + FACTS + "}"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail").asString()
                .contains("2027-01-01");
        String badFact = FACTS.replace("\"2027-02-01T00:00:00Z\"", "\"tomorrow\"");
        assertThat(post("/api/rules/evaluate", "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted("[]") + ", \"context\": "
                + badFact + "}")).hasStatus(HttpStatus.BAD_REQUEST);
        String badWhen = OVERRIDE.replace("2026-12-23T09:00:00Z", "soon");
        assertThat(post("/api/rules/evaluate", "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted(badWhen)
                + ", \"context\": " + FACTS + "}")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aMissingFactIsUnprocessableEvenWhenAnotherRuleIsOverridden() {
        String request = "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted(OVERRIDE) + ", \"context\": " + context("") + "}";
        assertThat(post("/api/rules/evaluate", request)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.fact").isEqualTo("orderDate");
    }

    @Test
    void aFactOfTheWrongKindIsABadRequest() {
        String request = "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted("[]") + ", \"context\": " + context("""
                {"type": "proposition", "name": "isMember", "value": true},
                {"type": "proposition", "name": "isWeekend", "value": false},
                {"type": "proposition", "name": "orderDate", "value": true}""") + "}";
        assertThat(post("/api/rules/evaluate", request)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                .extractingPath("$.detail").asString().contains("orderDate");
    }

    @Test
    void aMissingRuleSetOrContextIsABadRequest() {
        assertThat(post("/api/rules/evaluate", "{\"context\": " + FACTS + "}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/rules/evaluate", "{\"ruleSet\": " + WEEKDAY_MEMBER.formatted("[]") + "}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }
}
