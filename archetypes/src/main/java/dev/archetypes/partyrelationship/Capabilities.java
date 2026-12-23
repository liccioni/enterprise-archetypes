package dev.archetypes.partyrelationship;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.rule.RuleContext;
import java.util.Objects;

/**
 * Facts about what a party is able to do, such as a skill level, checked against the requirements of role types
 * and responsibilities (§5.9).
 *
 * <p>The book makes Capabilities a kind of RuleContext; {@link RuleContext} is a record, so this holds one.
 *
 * @param party whose capabilities these are
 * @param facts the facts
 */
public record Capabilities(PartyIdentifier party, RuleContext facts) {

    public Capabilities {
        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(facts, "facts");
    }

    /** No recorded facts for {@code party}. */
    public static Capabilities none(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        return new Capabilities(party, RuleContext.named("capabilities of " + party.identifier()));
    }
}
