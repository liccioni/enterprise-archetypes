package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The facts a rule is evaluated against, plus any overrides raised in this particular situation (§12.15).
 *
 * <p>A context holds each fact once: a second fact with the same name is refused rather than shadowing the first.
 * The book's add operations return a new context here, since a context is immutable.
 *
 * @param name what the situation is called
 * @param elements the facts; null means empty
 * @param ruleOverrides overrides raised in this situation, at most one per rule; null means empty
 */
public record RuleContext(String name, List<RuleElement> elements, List<RuleOverride> ruleOverrides) {

    public RuleContext {
        Preconditions.requireNonBlank(name, "name");
        elements = Lists.copy(elements, "elements");
        ruleOverrides = Lists.copy(ruleOverrides, "ruleOverrides");
        requireUnique(elements.stream().map(RuleElement::name).toList(), "fact");
        requireUnique(ruleOverrides.stream().map(RuleOverride::ruleName).toList(), "override for rule");
    }

    /** An empty context. */
    public static RuleContext named(String name) {
        return new RuleContext(name, List.of(), List.of());
    }

    public RuleContext withProposition(String name, boolean value) {
        return withElement(new Proposition(name, value));
    }

    public RuleContext withVariable(String name, BigDecimal value) {
        return withElement(new NumberVariable(name, value));
    }

    public RuleContext withDateVariable(String name, Instant value) {
        return withElement(new DateVariable(name, value));
    }

    public RuleContext withRuleOverride(RuleOverride override) {
        return new RuleContext(name, elements, concat(ruleOverrides, List.of(override)));
    }

    /**
     * A context with this one's name holding both contexts' facts and overrides.
     *
     * @throws IllegalArgumentException if both hold a fact with the same name, or an override for the same rule
     */
    public RuleContext append(RuleContext other) {
        return new RuleContext(name, concat(elements, other.elements), concat(ruleOverrides, other.ruleOverrides));
    }

    public Optional<RuleElement> findElement(String name) {
        return elements.stream().filter(element -> element.name().equals(name)).findFirst();
    }

    public Optional<RuleOverride> findRuleOverride(String ruleName) {
        return ruleOverrides.stream().filter(override -> override.ruleName().equals(ruleName)).findFirst();
    }

    private RuleContext withElement(RuleElement element) {
        return new RuleContext(name, concat(elements, List.of(element)), ruleOverrides);
    }

    private static <T> List<T> concat(List<T> first, List<T> second) {
        List<T> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    private static void requireUnique(List<String> names, String what) {
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            if (!seen.add(name)) {
                throw new IllegalArgumentException("context already has a " + what + " named " + name);
            }
        }
    }
}
