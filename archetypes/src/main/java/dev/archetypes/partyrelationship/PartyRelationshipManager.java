package dev.archetypes.partyrelationship;

import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.rule.RuleContext;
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

    /** A context with no facts, used when none is given. */
    RuleContext NO_FACTS = RuleContext.named("none");

    /**
     * Gives a known party a new role of this type, with no facts to check the type's requirements against.
     *
     * @see #assignRole(PartyIdentifier, PartyRoleType, RuleContext)
     */
    default PartyRole assignRole(PartyIdentifier party, PartyRoleType type) {
        return assignRole(party, type, NO_FACTS);
    }

    /**
     * Gives a known party a new role of this type, checking the type's requirements against {@code facts}.
     *
     * @throws java.util.NoSuchElementException if the party isn't known, or the type has requirements and
     *     {@code facts} lacks a fact they need
     * @throws dev.archetypes.common.RuleViolationException (§5.7) if that kind of party can't play the role, or the
     *     requirements aren't met
     * @throws IllegalArgumentException if a different role type with the same name is already in use
     */
    PartyRole assignRole(PartyIdentifier party, PartyRoleType type, RuleContext facts);

    /**
     * Records a relationship of this type between two known roles.
     *
     * <p>Relationships are directed, so for a symmetric type such as Siblings, (A, B) and (B, A) are two different
     * relationships; recording both is allowed.
     *
     * <p>This overload has no facts to check the type's requirements against.
     *
     * @see #formRelationship(PartyRoleIdentifier, PartyRoleIdentifier, PartyRelationshipType, RuleContext)
     */
    default PartyRelationship formRelationship(
            PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type) {
        return formRelationship(client, supplier, type, NO_FACTS);
    }

    /**
     * Records a relationship of this type between two known roles, checking the type's requirements against
     * {@code facts}.
     *
     * @throws java.util.NoSuchElementException if either role, or the party playing it, isn't known, or the type
     *     has requirements and {@code facts} lacks a fact they need
     * @throws dev.archetypes.common.RuleViolationException (§5.7) if the relationship type doesn't allow these
     *     role types on these sides, or its requirements aren't met
     * @throws IllegalArgumentException if the roles are the same, the same relationship is already recorded, or a
     *     different relationship type with the same name is already in use
     */
    PartyRelationship formRelationship(
            PartyRoleIdentifier client,
            PartyRoleIdentifier supplier,
            PartyRelationshipType type,
            RuleContext facts);

    Optional<PartyRole> findRole(PartyRoleIdentifier id);

    /** The party playing this role, if the role is known and its party still is. */
    Optional<Party> findPartyByPartyRoleIdentifier(PartyRoleIdentifier id);

    /** Every role this party plays, in the order assigned. */
    List<PartyRole> rolesOf(PartyIdentifier party);

    /** Every relationship this role is in, on either side, in the order formed. */
    List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role);
}
