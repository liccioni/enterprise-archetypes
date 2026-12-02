package dev.archetypes.rule;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A decision to replace a rule's result, with the audit trail of who raised it, who authorized it and why (§12.20).
 *
 * <p>The book leaves the reason optional; here it is required, because the override exists to leave that trail.
 *
 * @param ruleName the rule whose result is replaced
 * @param override the result to use instead
 * @param why the reason for the override
 * @param when when it was raised
 * @param raisedBy who raised it
 * @param authorizedBy who authorized it, possibly nobody; null means empty
 */
public record RuleOverride(
        String ruleName,
        boolean override,
        String why,
        Instant when,
        PartySignature raisedBy,
        List<PartySignature> authorizedBy) {

    public RuleOverride {
        Preconditions.requireNonBlank(ruleName, "ruleName");
        Preconditions.requireNonBlank(why, "why");
        Objects.requireNonNull(when, "when");
        Objects.requireNonNull(raisedBy, "raisedBy");
        authorizedBy = Lists.copy(authorizedBy, "authorizedBy");
    }
}
