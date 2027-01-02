package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.rule.DateVariable;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Facts as the API writes them: a JSON object of name to value, where a number is a number variable, true or false
 * a proposition, and an ISO-8601 instant a date variable (§12.12–12.14). Used for capabilities (§5.9) and for the
 * outcomes a responsibility is assessed against (§5.8).
 */
public final class Facts {

    private Facts() {}

    public static RuleContext fromJson(JsonNode node, String contextName) {
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("facts must be a JSON object of name to value");
        }
        RuleContext facts = RuleContext.named(contextName);
        for (Map.Entry<String, JsonNode> fact : node.properties()) {
            String name = fact.getKey();
            JsonNode value = fact.getValue();
            if (value.isNumber()) {
                facts = facts.withVariable(name, value.decimalValue());
            } else if (value.isBoolean()) {
                facts = facts.withProposition(name, value.booleanValue());
            } else if (value.isString() && instant(value.stringValue()) != null) {
                facts = facts.withDateVariable(name, instant(value.stringValue()));
            } else {
                throw new IllegalArgumentException(
                        "fact " + name + " must be a number, true/false or an ISO date-time");
            }
        }
        return facts;
    }

    static ObjectNode toJson(RuleContext facts) {
        ObjectNode node = Json.object();
        facts.elements().forEach(element -> {
            switch (element) {
                case NumberVariable number -> node.put(number.name(), number.value());
                case Proposition proposition -> node.put(proposition.name(), proposition.value());
                case DateVariable date -> node.put(date.name(), date.value().toString());
            }
        });
        return node;
    }

    private static Instant instant(String text) {
        try {
            return Instant.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
