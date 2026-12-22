package dev.archetypes.example.spring.rule;

import dev.archetypes.example.spring.persistence.Json;
import dev.archetypes.example.spring.persistence.LibraryJson;
import dev.archetypes.rule.DateLiteral;
import dev.archetypes.rule.NumberLiteral;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.PropositionName;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleOverride;
import dev.archetypes.rule.RuleSet;
import dev.archetypes.rule.RuleTerm;
import dev.archetypes.rule.VariableName;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A {@link RuleSet} as JSON and back, written by hand (Decision 3): rules in order, each a list of terms tagged by
 * {@code "type"} ({@code proposition}, {@code variable}, {@code operator}, or a {@code number} or {@code date}
 * literal whose {@code "value"} is a string, so a number keeps its scale), then the rule overrides with their
 * signatures.
 */
public final class RuleSetJson {

    private RuleSetJson() {}

    public static String toJson(RuleSet ruleSet) {
        return Json.write(node(ruleSet));
    }

    public static RuleSet fromJson(String json) {
        return ruleSet(Json.read(json));
    }

    /** {@code ruleSet} as a JSON node, for JSON that holds a rule set among other things. */
    public static ObjectNode node(RuleSet ruleSet) {
        Objects.requireNonNull(ruleSet, "ruleSet");
        ObjectNode node = Json.object();
        node.put("name", ruleSet.name());
        node.set("rules", Json.array(ruleSet.rules().stream().toList(), RuleSetJson::rule));
        node.set("ruleOverrides", Json.array(ruleSet.ruleOverrides(), RuleSetJson::override));
        return node;
    }

    public static RuleSet ruleSet(JsonNode node) {
        return new RuleSet(Json.requiredString(node, "name"),
                new LinkedHashSet<>(Json.list(node.get("rules"), RuleSetJson::rule)),
                Json.list(node.get("ruleOverrides"), RuleSetJson::override));
    }

    private static ObjectNode rule(Rule rule) {
        ObjectNode node = Json.object();
        node.put("name", rule.name());
        node.set("terms", Json.array(rule.terms(), RuleSetJson::term));
        return node;
    }

    private static Rule rule(JsonNode node) {
        return new Rule(Json.requiredString(node, "name"), Json.list(node.get("terms"), RuleSetJson::term));
    }

    private static ObjectNode term(RuleTerm term) {
        ObjectNode node = Json.object();
        switch (term) {
            case PropositionName(String name) -> node.put("type", "proposition").put("name", name);
            case VariableName(String name) -> node.put("type", "variable").put("name", name);
            case Operator operator -> node.put("type", "operator").put("operator", operator.name());
            case NumberLiteral(BigDecimal value) -> {
                node.put("type", "number");
                Json.putDecimal(node, "value", value);
            }
            case DateLiteral(Instant value) -> {
                node.put("type", "date");
                Json.putInstant(node, "value", value);
            }
        }
        return node;
    }

    private static RuleTerm term(JsonNode node) {
        String type = Json.requiredString(node, "type");
        return switch (type) {
            case "proposition" -> new PropositionName(Json.requiredString(node, "name"));
            case "variable" -> new VariableName(Json.requiredString(node, "name"));
            case "operator" -> Operator.valueOf(Json.requiredString(node, "operator"));
            case "number" -> new NumberLiteral(new BigDecimal(Json.requiredString(node, "value")));
            case "date" -> new DateLiteral(Instant.parse(Json.requiredString(node, "value")));
            default -> throw new IllegalArgumentException("unknown rule term type " + type);
        };
    }

    static ObjectNode override(RuleOverride override) {
        ObjectNode node = Json.object();
        node.put("ruleName", override.ruleName());
        node.put("override", override.override());
        node.put("why", override.why());
        Json.putInstant(node, "when", override.when());
        node.set("raisedBy", LibraryJson.signature(override.raisedBy()));
        node.set("authorizedBy", Json.array(override.authorizedBy(), LibraryJson::signature));
        return node;
    }

    static RuleOverride override(JsonNode node) {
        return new RuleOverride(Json.requiredString(node, "ruleName"), Json.bool(node, "override"),
                Json.requiredString(node, "why"), Json.instant(node, "when"),
                LibraryJson.signature(node.required("raisedBy")),
                Json.list(node.get("authorizedBy"), LibraryJson::signature));
    }
}
