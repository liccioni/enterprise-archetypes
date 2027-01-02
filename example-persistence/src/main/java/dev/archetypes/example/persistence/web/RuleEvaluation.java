package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.rule.DateVariable;
import dev.archetypes.rule.NumberVariable;
import dev.archetypes.rule.Proposition;
import dev.archetypes.rule.RuleElement;
import dev.archetypes.rule.RuleExplanation;
import dev.archetypes.rule.RuleSetExplanation;
import dev.archetypes.rule.RuleSetExplanation.RuleOutcome;
import tools.jackson.databind.node.ObjectNode;

/**
 * A rule set's explanation as the API shows it: the result, then per rule its value, the override that set it (why
 * and who raised it) or the value each of its terms left, by position. A proposition's value is true or false, a
 * number's a string that keeps its scale, a date's an ISO-8601 instant.
 */
public final class RuleEvaluation {

    private RuleEvaluation() {}

    public static ObjectNode of(RuleSetExplanation explanation) {
        ObjectNode node = Json.object();
        node.put("result", explanation.result().value());
        node.set("rules", Json.array(explanation.outcomes(), RuleEvaluation::outcome));
        return node;
    }

    private static ObjectNode outcome(RuleOutcome outcome) {
        ObjectNode node = Json.object();
        node.put("name", outcome.ruleName());
        node.put("value", outcome.value());
        if (outcome.override() == null) {
            node.putNull("override");
            node.set("steps", Json.array(outcome.explanation().steps(), RuleEvaluation::step));
        } else {
            ObjectNode override = node.putObject("override");
            override.put("why", outcome.override().why());
            override.put("raisedBy", outcome.override().raisedBy().partyIdentifier().identifier());
            node.putNull("steps");
        }
        return node;
    }

    private static ObjectNode step(RuleExplanation.Step step) {
        ObjectNode node = Json.object();
        node.put("position", step.position());
        RuleElement value = step.value();
        switch (value) {
            case Proposition proposition -> node.put("value", proposition.value());
            case NumberVariable number -> Json.putDecimal(node, "value", number.value());
            case DateVariable date -> Json.putInstant(node, "value", date.value());
        }
        return node;
    }
}
