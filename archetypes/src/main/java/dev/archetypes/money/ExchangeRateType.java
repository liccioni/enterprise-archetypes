package dev.archetypes.money;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A category of exchange rate that says when its rates may be offered (§11.8.1), e.g. a better rate for banks than
 * for individuals. Rates name their type by {@code identifier}; a {@link CurrencyConverter} keeps the types.
 *
 * @param identifier unique among a converter's types
 * @param description nullable, but not blank
 * @param validity when the type is in force (the book's {@code validFrom}/{@code validTo})
 * @param applicabilityRules rule sets that must all hold for the type to apply; null means empty, so it applies to
 *     everyone
 */
public record ExchangeRateType(
        String identifier, String description, ValidityPeriod validity, List<RuleSet> applicabilityRules) {

    public ExchangeRateType {
        Preconditions.requireNonBlank(identifier, "identifier");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(validity, "validity");
        if (applicabilityRules == null) {
            applicabilityRules = List.of();
        }
        applicabilityRules.forEach(rules -> Objects.requireNonNull(rules, "applicabilityRules"));
        applicabilityRules = List.copyOf(applicabilityRules);
    }

    /** A type with no description, always in force, that applies to everyone. */
    public static ExchangeRateType of(String identifier) {
        return new ExchangeRateType(identifier, null, ValidityPeriod.ALWAYS, List.of());
    }

    /**
     * True when every applicability rule set holds for {@code context}; validity is checked by {@link #isValidAt}.
     *
     * @throws java.util.NoSuchElementException if a rule names a fact the context lacks
     */
    public boolean isApplicable(RuleContext context) {
        Objects.requireNonNull(context, "context");
        // Every set is evaluated, as RuleSet does for its rules, so a missing fact is reported whatever the order.
        return !applicabilityRules.stream().map(rules -> rules.evaluate(context).value()).toList().contains(false);
    }

    public boolean isValidAt(Instant at) {
        return validity.contains(Objects.requireNonNull(at, "at"));
    }
}
