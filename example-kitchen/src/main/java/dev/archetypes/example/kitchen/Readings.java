package dev.archetypes.example.kitchen;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleElement;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * A run's readings as the facts its checks are assessed against: a number is a variable ({@code fridgeTemp 3}) and
 * true or false a proposition ({@code handWashStocked}). The kitchen only turns them into facts; whether a check
 * passes is the library's call.
 */
public final class Readings {

    private Readings() {}

    /** The readings as a context called {@code name}; a reading that is neither a number nor a boolean is refused. */
    public static RuleContext context(String name, Map<String, JsonNode> readings) {
        RuleContext context = RuleContext.named(name);
        for (Map.Entry<String, JsonNode> reading : Requests.required(readings, "readings").entrySet()) {
            String field = "reading " + reading.getKey();
            JsonNode value = reading.getValue();
            if (value != null && value.isNumber()) {
                context = context.withVariable(reading.getKey(), Requests.decimal(value.decimalValue(), field));
            } else if (value != null && value.isBoolean()) {
                context = context.withProposition(reading.getKey(), value.booleanValue());
            } else {
                throw new IllegalArgumentException(field + " must be a number or true or false, not " + value);
            }
        }
        return context;
    }

    /** Each reading's value by name, in the order they were given: a number or a boolean. */
    public static Map<String, Object> values(RuleContext context) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (RuleElement element : context.elements()) {
            values.put(element.name(), element instanceof Proposition proposition
                    ? proposition.value()
                    : ((NumberVariable) element).value());
        }
        return values;
    }
}
