package dev.archetypes.example.spring.web;

import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleParser;
import java.util.Objects;

/** A rule written as text (infix, §12.16), to be read into its terms. */
record NewRuleText(String name, String condition) {

    Rule toRule() {
        return RuleParser.parse(Objects.requireNonNull(name, "name"), Objects.requireNonNull(condition, "condition"));
    }
}
