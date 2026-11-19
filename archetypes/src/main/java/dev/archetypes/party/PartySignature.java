package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.Objects;

/**
 * A record that a party signed something, and when (§4.8).
 *
 * @param partyIdentifier who signed
 * @param when when they signed
 * @param reason why they signed; nullable
 * @param authentication how their identity was checked; nullable
 */
public record PartySignature(
        PartyIdentifier partyIdentifier, Instant when, String reason, PartyAuthentication authentication) {

    public PartySignature {
        Objects.requireNonNull(partyIdentifier, "partyIdentifier");
        Objects.requireNonNull(when, "when");
        Preconditions.requireNullOrNonBlank(reason, "reason");
    }
}
