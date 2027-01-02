package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

/** Readings as the facts a check's rules are assessed against. */
class ReadingsTest {

    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    @Test
    void numbersAreVariablesAndBooleansPropositions() {
        Map<String, JsonNode> readings = new LinkedHashMap<>();
        readings.put("freezerTemp", JSON.numberNode(new BigDecimal("-19.5")));
        readings.put("fridgeTemp", JSON.numberNode(3));
        readings.put("handWashStocked", JSON.booleanNode(true));

        RuleContext context = Readings.context("Opening checks", readings);

        assertThat(context.name()).isEqualTo("Opening checks");
        assertThat(context.elements()).containsExactly(new NumberVariable("freezerTemp", new BigDecimal("-19.5")),
                new NumberVariable("fridgeTemp", new BigDecimal("3")), new Proposition("handWashStocked", true));
        assertThat(Readings.values(context)).containsExactly(Map.entry("freezerTemp", new BigDecimal("-19.5")),
                Map.entry("fridgeTemp", new BigDecimal("3")), Map.entry("handWashStocked", true));
    }

    @Test
    void aNonNumericReadingIsABadRequest() {
        assertThatThrownBy(() -> Readings.context("Opening checks", Map.of("freezerTemp", JSON.stringNode("cold"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("reading freezerTemp must be a number or true or false, not \"cold\"");
        Map<String, JsonNode> missing = new LinkedHashMap<>();
        missing.put("fridgeTemp", null);
        assertThatThrownBy(() -> Readings.context("Opening checks", missing))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reading fridgeTemp");
    }

    @Test
    void readingsAreRequiredAndNumbersKeptToASaneSize() {
        assertThatThrownBy(() -> Readings.context("Opening checks", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("readings is required");
        assertThatThrownBy(() -> Readings.context("Opening checks",
                Map.of("fridgeTemp", JSON.numberNode(new BigDecimal("1E+999")))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reading fridgeTemp");
    }
}
