package dev.archetypes.example.persistence.rule;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.rule.DateVariable;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleElement;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A {@link RuleContext} as JSON and back, written by hand: its elements in order, each tagged by {@code "type"}
 * ({@code proposition}, {@code number} or {@code date}, a number's value a string so it keeps its scale), then its
 * rule overrides as {@link RuleSetJson} writes them.
 */
public final class RuleContextJson {

    private RuleContextJson() {}

    public static String toJson(RuleContext context) {
        return Json.write(node(context));
    }

    public static RuleContext fromJson(String json) {
        return context(Json.read(json));
    }

    public static ObjectNode node(RuleContext context) {
        Objects.requireNonNull(context, "context");
        ObjectNode node = Json.object();
        node.put("name", context.name());
        node.set("elements", Json.array(context.elements(), RuleContextJson::element));
        node.set("ruleOverrides", Json.array(context.ruleOverrides(), RuleSetJson::override));
        return node;
    }

    public static RuleContext context(JsonNode node) {
        return new RuleContext(Json.requiredString(node, "name"), Json.list(node.get("elements"),
                RuleContextJson::element), Json.list(node.get("ruleOverrides"), RuleSetJson::override));
    }

    private static ObjectNode element(RuleElement element) {
        ObjectNode node = Json.object();
        switch (element) {
            case Proposition proposition -> node.put("type", "proposition").put("name", proposition.name())
                    .put("value", proposition.value());
            case NumberVariable(String name, BigDecimal value) -> {
                node.put("type", "number").put("name", name);
                Json.putDecimal(node, "value", value);
            }
            case DateVariable(String name, Instant value) -> {
                node.put("type", "date").put("name", name);
                Json.putInstant(node, "value", value);
            }
        }
        return node;
    }

    private static RuleElement element(JsonNode node) {
        String type = Json.requiredString(node, "type");
        String name = Json.requiredString(node, "name");
        return switch (type) {
            case "proposition" -> new Proposition(name, Json.bool(node, "value"));
            case "number" -> new NumberVariable(name, Json.decimal(node, "value"));
            case "date" -> new DateVariable(name, Json.instant(node, "value"));
            default -> throw new IllegalArgumentException("unknown rule context element type " + type);
        };
    }
}
