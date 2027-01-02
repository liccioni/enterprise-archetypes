package dev.archetypes.example.persistence.web;

import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleParser;
import java.util.Objects;

/** A rule written as text (infix, §12.16), to be read into its terms. */
public record NewRuleText(String name, String condition) {

    public Rule toRule() {
        return RuleParser.parse(Objects.requireNonNull(name, "name"), Objects.requireNonNull(condition, "condition"));
    }
}
