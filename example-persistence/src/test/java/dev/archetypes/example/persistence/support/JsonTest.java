package dev.archetypes.example.persistence.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class JsonTest {

    @Test
    void aMissingOrNullFieldReadsAsNull() {
        JsonNode node = Json.read("{\"present\":\"x\",\"nothing\":null}");

        assertThat(Json.string(node, "present")).isEqualTo("x");
        assertThat(Json.string(node, "nothing")).isNull();
        assertThat(Json.string(node, "absent")).isNull();
        assertThat(Json.instant(node, "nothing")).isNull();
        assertThat(Json.decimal(node, "absent")).isNull();
    }

    @Test
    void aMissingOrNullRequiredFieldIsRefused() {
        JsonNode node = Json.read("{\"nothing\":null}");

        assertThatThrownBy(() -> Json.requiredString(node, "absent"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("JSON has no absent: {\"nothing\":null}");
        assertThatThrownBy(() -> Json.requiredString(node, "nothing"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageStartingWith("JSON has no nothing");
    }

    @Test
    void decimalsKeepTheirScaleAndANullDecimalStaysNull() {
        ObjectNode node = Json.object();
        Json.putDecimal(node, "rate", new BigDecimal("17.50"));
        Json.putDecimal(node, "none", null);

        JsonNode back = Json.read(Json.write(node));

        assertThat(Json.decimal(back, "rate")).hasToString("17.50");
        assertThat(back.has("none")).isTrue();
        assertThat(Json.decimal(back, "none")).isNull();
    }

    @Test
    void instantsKeepTheirNanosecondsAndANullInstantStaysNull() {
        Instant when = Instant.parse("2026-12-04T17:30:00.123456789Z");
        ObjectNode node = Json.object();
        Json.putInstant(node, "when", when);
        Json.putInstant(node, "never", null);

        JsonNode back = Json.read(Json.write(node));

        assertThat(Json.instant(back, "when")).isEqualTo(when);
        assertThat(Json.instant(back, "never")).isNull();
    }

    @Test
    void aMissingOrNullArrayReadsAsEmpty() {
        JsonNode node = Json.read("{\"names\":[\"a\",\"b\"],\"nothing\":null}");

        assertThat(Json.strings(node.get("names"))).containsExactly("a", "b");
        assertThat(Json.strings(node.get("nothing"))).isEmpty();
        assertThat(Json.strings(node.get("absent"))).isEmpty();
        assertThat(Json.strings(node.path("absent"))).isEmpty();
    }

    @Test
    void aRequiredInstantThatIsNotIsoIsRefused() {
        ObjectNode node = Json.object();
        node.put("when", "yesterday");

        assertThatThrownBy(() -> Json.requiredInstant(node, "when"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("when should be an ISO-8601 instant")
                .hasMessageEndingWith("but is yesterday");
    }
}
