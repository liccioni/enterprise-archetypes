package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.rule.RuleContextJson;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.Objects;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The rule playground's rule work (ch 12): reading a rule from text, and evaluating a rule set with its reasons. */
@RestController
@RequestMapping("/api/rules")
class RuleController {

    /** Reads a rule written in infix (§12.16) into its terms; a syntax error is a 400 naming its column. */
    @PostMapping("/parse")
    ObjectNode parse(@RequestBody NewRuleText request) {
        RuleSet single = RuleSet.of("parsed", request.toRule());
        return (ObjectNode) RuleSetJson.node(single).get("rules").get(0);
    }

    /**
     * Evaluates a rule set against a context, both in their stored JSON forms, giving each rule's override or each
     * term's value. A missing fact is a 422.
     */
    @PostMapping("/evaluate")
    ObjectNode evaluate(@RequestBody JsonNode request) {
        RuleSet ruleSet = RuleSetJson.ruleSet(Objects.requireNonNull(request.get("ruleSet"), "ruleSet"));
        RuleContext context = RuleContextJson.context(Objects.requireNonNull(request.get("context"), "context"));
        return RuleEvaluation.of(ruleSet.explain(context));
    }
}
