package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Rules that must all hold, with any overrides agreed for the set as a whole (§12.19–12.20).
 *
 * <p>The book's RuleSet has no name; one is added so a result or an error can say which set it came from.
 *
 * <p>When a rule is overridden both here and in the context, the context's override wins: it was raised in the
 * specific situation being evaluated. An overridden rule isn't evaluated, so its facts may be absent.
 *
 * @param name what the set is called; its result is named after it
 * @param rules at least one rule, with unique names; kept in the order given
 * @param ruleOverrides overrides of this set's rules, at most one per rule; null means empty
 */
public record RuleSet(String name, Set<Rule> rules, List<RuleOverride> ruleOverrides) {

    public RuleSet {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(rules, "rules");
        rules.forEach(rule -> Objects.requireNonNull(rule, "rules"));
        if (rules.isEmpty()) {
            throw new IllegalArgumentException("rule set " + name + " needs at least one rule");
        }
        rules = Collections.unmodifiableSet(new LinkedHashSet<>(rules));
        requireUniqueNames(rules.stream().map(Rule::name).toList(), name);
        ruleOverrides = Lists.copy(ruleOverrides, "ruleOverrides");
        Set<String> ruleNames = rules.stream().map(Rule::name).collect(Collectors.toSet());
        Set<String> overridden = new HashSet<>();
        for (RuleOverride override : ruleOverrides) {
            if (!ruleNames.contains(override.ruleName())) {
                throw new IllegalArgumentException(
                        "rule set " + name + " has no rule named " + override.ruleName() + " to override");
            }
            if (!overridden.add(override.ruleName())) {
                throw new IllegalArgumentException(
                        "rule set " + name + " already has an override for rule " + override.ruleName());
            }
        }
    }

    /**
     * A set of {@code rules} with no overrides.
     *
     * @throws IllegalArgumentException if there are no rules or two share a name
     */
    public static RuleSet of(String name, Rule... rules) {
        List<Rule> list = List.of(rules);
        requireUniqueNames(list.stream().map(Rule::name).toList(), name);
        return new RuleSet(name, new LinkedHashSet<>(list), List.of());
    }

    /** A copy of this set with {@code override} added, as the book's addRuleOverride does. */
    public RuleSet withRuleOverride(RuleOverride override) {
        List<RuleOverride> overrides = new ArrayList<>(ruleOverrides);
        overrides.add(Objects.requireNonNull(override, "override"));
        return new RuleSet(name, rules, overrides);
    }

    /**
     * True, in a proposition named after the set, when every rule holds after overrides.
     *
     * @throws java.util.NoSuchElementException if a rule that isn't overridden names a fact the context lacks
     */
    public Proposition evaluate(RuleContext context) {
        Objects.requireNonNull(context, "context");
        // Every rule is evaluated, with no short-circuit, so a missing fact is reported whatever the rules' order.
        List<Boolean> results = rules.stream().map(rule -> resultOf(rule, context)).toList();
        return new Proposition(name, !results.contains(false));
    }

    private boolean resultOf(Rule rule, RuleContext context) {
        Optional<RuleOverride> override = context.findRuleOverride(rule.name())
                .or(() -> ruleOverrides.stream().filter(o -> o.ruleName().equals(rule.name())).findFirst());
        return override.map(RuleOverride::override).orElseGet(() -> rule.evaluate(context).value());
    }

    private static void requireUniqueNames(List<String> ruleNames, String setName) {
        Set<String> seen = new HashSet<>();
        for (String ruleName : ruleNames) {
            if (!seen.add(ruleName)) {
                throw new IllegalArgumentException("rule set " + setName + " has two rules named " + ruleName);
            }
        }
    }
}
