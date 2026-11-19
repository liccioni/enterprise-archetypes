package dev.archetypes.partyrelationship;

import dev.archetypes.party.PartyIdentifier;
import java.util.Objects;

/**
 * A role a party plays, such as Employee (§5.3).
 *
 * <p>The book makes the type and identifier optional; here both are always present, and the role's name and
 * description come from its type (§5.6). The role refers to its party by identifier. Equality and hash code use
 * {@link #id()} only.
 *
 * @param id unique identifier
 * @param party the party playing the role
 * @param type what kind of role it is
 */
public record PartyRole(PartyRoleIdentifier id, PartyIdentifier party, PartyRoleType type) {

    public PartyRole {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(type, "type");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PartyRole that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
