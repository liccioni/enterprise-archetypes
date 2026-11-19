package dev.archetypes.partyrelationship;

import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import java.util.List;
import java.util.Optional;

/**
 * Records the roles parties play and the relationships between those roles, enforcing the book's rules on which
 * can be connected (§5.7).
 *
 * <p>The book has no manager for this; it is added so the rules that involve several objects have one place to
 * live. It also takes over {@code findPartyByPartyRoleIdentifier} from the book's PartyManager (§4.23).
 */
public interface PartyRelationshipManager {

    /**
     * Gives a known party a new role of this type.
     *
     * @throws java.util.NoSuchElementException if the party isn't known
     * @throws dev.archetypes.common.RuleViolationException (§5.7) if that kind of party can't play the role
     * @throws IllegalArgumentException if a different role type with the same name is already in use
     */
    PartyRole assignRole(PartyIdentifier party, PartyRoleType type);

    /**
     * Records a relationship of this type between two known roles.
     *
     * <p>Relationships are directed, so for a symmetric type such as Siblings, (A, B) and (B, A) are two different
     * relationships; recording both is allowed.
     *
     * @throws java.util.NoSuchElementException if either role, or the party playing it, isn't known
     * @throws dev.archetypes.common.RuleViolationException (§5.7) if the relationship type doesn't allow these
     *     role types on these sides
     * @throws IllegalArgumentException if the roles are the same, the same relationship is already recorded, or a
     *     different relationship type with the same name is already in use
     */
    PartyRelationship formRelationship(
            PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type);

    Optional<PartyRole> findRole(PartyRoleIdentifier id);

    /** The party playing this role, if the role is known and its party still is. */
    Optional<Party> findPartyByPartyRoleIdentifier(PartyRoleIdentifier id);

    /** Every role this party plays, in the order assigned. */
    List<PartyRole> rolesOf(PartyIdentifier party);

    /** Every relationship this role is in, on either side, in the order formed. */
    List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role);
}
