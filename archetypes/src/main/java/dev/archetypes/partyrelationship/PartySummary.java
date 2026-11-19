package dev.archetypes.partyrelationship;

import dev.archetypes.common.Preconditions;
import dev.archetypes.party.PartyIdentifier;

/**
 * A snapshot of a party's contact details for one purpose, such as an order (§5.11).
 *
 * <p>A snapshot doesn't change when the party does, so it holds plain text rather than references.
 *
 * @param identifier the party, if known; nullable
 * @param roleIdentifier the role the party played, if known; nullable
 * @param name mandatory
 * @param address mandatory, as a single line
 * @param telephoneNumber nullable
 * @param emailAddress nullable
 */
public record PartySummary(
        PartyIdentifier identifier,
        PartyRoleIdentifier roleIdentifier,
        String name,
        String address,
        String telephoneNumber,
        String emailAddress) {

    public PartySummary {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNonBlank(address, "address");
        Preconditions.requireNullOrNonBlank(telephoneNumber, "telephoneNumber");
        Preconditions.requireNullOrNonBlank(emailAddress, "emailAddress");
    }
}
