package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.rule.DateVariable;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class FactsTest {

    @Test
    void readsNumbersBooleansAndDates() {
        RuleContext facts = Facts.fromJson(Json.read("""
                {"age": 34, "rate": 2.5, "driver": true, "hired": "2026-12-01T09:00:00Z"}
                """), "alice");

        assertThat(facts.name()).isEqualTo("alice");
        assertThat(facts.findElement("age")).containsInstanceOf(NumberVariable.class);
        assertThat(((NumberVariable) facts.findElement("rate").orElseThrow()).value()).isEqualByComparingTo("2.5");
        assertThat(facts.findElement("driver")).contains(new Proposition("driver", true));
        assertThat(facts.findElement("hired"))
                .contains(new DateVariable("hired", Instant.parse("2026-12-01T09:00:00Z")));
    }

    @Test
    void writesWhatItReads() {
        RuleContext facts = RuleContext.named("x")
                .withVariable("age", new BigDecimal("34"))
                .withProposition("driver", false)
                .withDateVariable("hired", Instant.parse("2026-12-01T09:00:00Z"));

        assertThat(Json.write(Facts.toJson(facts)))
                .isEqualTo("{\"age\":34,\"driver\":false,\"hired\":\"2026-12-01T09:00:00Z\"}");
        assertThat(Facts.fromJson(Facts.toJson(facts), "x")).isEqualTo(facts);
    }

    @Test
    void refusesOtherValues() {
        for (String json : new String[] {"{\"skill\": \"x\"}", "{\"skill\": [1]}", "{\"skill\": null}",
                "{\"skill\": {\"level\": 1}}"}) {
            assertThatThrownBy(() -> Facts.fromJson(Json.read(json), "x"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("fact skill must be a number, true/false or an ISO date-time");
        }
    }

    @Test
    void factsAreAnObject() {
        assertThatThrownBy(() -> Facts.fromJson(Json.read("[1]"), "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("facts must be a JSON object of name to value");
        assertThatThrownBy(() -> Facts.fromJson(null, "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("facts must be a JSON object of name to value");
    }
}
