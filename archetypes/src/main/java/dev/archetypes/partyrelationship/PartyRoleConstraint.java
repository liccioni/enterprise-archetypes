package dev.archetypes.partyrelationship;

import dev.archetypes.party.Party;
import dev.archetypes.party.PartyKind;
import java.util.Objects;

/**
 * Allows one kind of party to play roles of a given type (§5.7).
 *
 * <p>The book names the kind with a free string; here it is {@link PartyKind}, so a typo can't silently refuse
 * every party.
 *
 * @param typeOfParty the kind of party allowed
 */
public record PartyRoleConstraint(PartyKind typeOfParty) {

    public PartyRoleConstraint {
        Objects.requireNonNull(typeOfParty, "typeOfParty");
    }

    public boolean canPlayRole(Party party) {
        Objects.requireNonNull(party, "party");
        return party.kind() == typeOfParty;
    }
}
