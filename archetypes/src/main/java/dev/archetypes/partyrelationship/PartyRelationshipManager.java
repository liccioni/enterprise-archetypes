package dev.archetypes.partyrelationship;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleElement;
import dev.archetypes.rule.RuleOverride;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * Records the roles parties play and the relationships between those roles, enforcing the book's rules on which
 * can be connected (§5.7).
 *
 * <p>The book has no manager for this; it is added so the rules that involve several objects have one place to
 * live. It also takes over {@code findPartyByPartyRoleIdentifier} from the book's PartyManager (§4.23).
 */
public interface PartyRelationshipManager {

    /** A context with no facts, for callers that have none to give. */
    RuleContext NO_FACTS = RuleContext.named("none");

    /**
     * Gives a known party a new role of this type, checking the type's requirements, and those of its mandatory
     * responsibilities, against the party's recorded capabilities (§5.9).
     *
     * @see #assignRole(PartyIdentifier, PartyRoleType, RuleContext)
     */
    default PartyRole assignRole(PartyIdentifier party, PartyRoleType type) {
        return assignRole(party, type, capabilitiesOf(party).facts());
    }

    /**
     * Gives a known party a new role of this type, checking the type's requirements against {@code facts}, and with
     * it every mandatory responsibility of the type (§5.8), whose requirements are checked against the same facts.
     * Either all of it is recorded or none.
     *
     * @throws java.util.NoSuchElementException if the party isn't known; a {@link
     *     dev.archetypes.rule.MissingFactException} if a requirement needs a fact {@code facts} lacks
     * @throws dev.archetypes.common.RuleViolationException §5.7 if that kind of party can't play the role, or the
     *     requirements aren't met; §5.8 if a mandatory responsibility's requirements aren't met
     * @throws IllegalArgumentException if a different role type with the same name is already in use
     */
    PartyRole assignRole(PartyIdentifier party, PartyRoleType type, RuleContext facts);

    /**
     * Records a relationship of this type between two known roles.
     *
     * <p>Relationships are directed, so for a symmetric type such as Siblings, (A, B) and (B, A) are two different
     * relationships; recording both is allowed.
     *
     * <p>This overload checks the type's requirements against both parties' recorded capabilities (§5.9); where
     * both record a fact with the same name, the supplier's counts.
     *
     * @see #formRelationship(PartyRoleIdentifier, PartyRoleIdentifier, PartyRelationshipType, RuleContext)
     */
    default PartyRelationship formRelationship(
            PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type) {
        RuleContext clientFacts = capabilitiesOf(partyOf(client, "client")).facts();
        RuleContext supplierFacts = capabilitiesOf(partyOf(supplier, "supplier")).facts();
        List<RuleElement> facts = new ArrayList<>(supplierFacts.elements());
        clientFacts.elements().stream()
                .filter(fact -> supplierFacts.findElement(fact.name()).isEmpty())
                .forEach(facts::add);
        List<RuleOverride> overrides = new ArrayList<>(supplierFacts.ruleOverrides());
        clientFacts.ruleOverrides().stream()
                .filter(override -> supplierFacts.findRuleOverride(override.ruleName()).isEmpty())
                .forEach(overrides::add);
        return formRelationship(client, supplier, type,
                new RuleContext(clientFacts.name() + " and " + supplierFacts.name(), facts, overrides));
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

    /**
     * Makes a role type known before any role uses it, so it can be found by name. An extension: the book has no
     * registry of types.
     *
     * @return the type known under its name: {@code type}, or an equal one already known
     * @throws IllegalArgumentException if a different role type with the same name is already known
     */
    PartyRoleType defineRoleType(PartyRoleType type);

    /** The role type known under this name, whether defined or used by a role. */
    Optional<PartyRoleType> findRoleType(String name);

    /**
     * Makes a relationship type known before any relationship uses it, so it can be found by name.
     *
     * @return the type known under its name
     * @throws IllegalArgumentException if a different relationship type with the same name is already known
     */
    PartyRelationshipType defineRelationshipType(PartyRelationshipType type);

    /** The relationship type known under this name, whether defined or used by a relationship. */
    Optional<PartyRelationshipType> findRelationshipType(String name);

    /**
     * Records what a known party is capable of (§5.9), replacing what was recorded before.
     *
     * @throws java.util.NoSuchElementException if the party isn't known
     */
    void recordCapabilities(Capabilities capabilities);

    /**
     * What a known party is recorded as capable of (§5.9); {@link Capabilities#none} if nothing is recorded.
     *
     * @throws java.util.NoSuchElementException if the party isn't known
     */
    Capabilities capabilitiesOf(PartyIdentifier party);

    /**
     * Gives a role one of its type's optional responsibilities (§5.8), checking the responsibility's requirements
     * against the capabilities recorded for the role's party (§5.9).
     *
     * @see #assignResponsibility(PartyRoleIdentifier, String, ValidityPeriod, PartySignature, RuleContext)
     */
    default AssignedResponsibility assignResponsibility(
            PartyRoleIdentifier role, String name, ValidityPeriod period, PartySignature assignedBy) {
        return assignResponsibility(role, name, period, assignedBy, capabilitiesOf(partyOf(role, "")).facts());
    }

    /**
     * Gives a role one of its type's optional responsibilities (§5.8), checking the responsibility's requirements
     * against {@code facts}.
     *
     * @param period when it applies; {@link ValidityPeriod#ALWAYS} for no limit
     * @param assignedBy who assigned it; nullable
     * @throws java.util.NoSuchElementException if the role isn't known; a {@link
     *     dev.archetypes.rule.MissingFactException} if a requirement needs a fact {@code facts} lacks
     * @throws dev.archetypes.common.RuleViolationException §5.8 if the role's type has no optional responsibility
     *     with this name (mandatory ones come with the role), or its requirements aren't met
     * @throws IllegalArgumentException if the role already has it
     */
    AssignedResponsibility assignResponsibility(
            PartyRoleIdentifier role, String name, ValidityPeriod period, PartySignature assignedBy, RuleContext facts);

    /**
     * A role's responsibilities (§5.8): its mandatory ones by name, then the optional ones in the order given.
     *
     * @throws java.util.NoSuchElementException if the role isn't known
     */
    List<AssignedResponsibility> responsibilitiesOf(PartyRoleIdentifier role);

    /**
     * Whether {@code outcome} fulfils a responsibility the role has, by its conditions of satisfaction (§5.8).
     *
     * @throws java.util.NoSuchElementException if the role isn't known or doesn't have the responsibility
     * @throws IllegalStateException if the responsibility has no conditions of satisfaction
     */
    default boolean assess(PartyRoleIdentifier role, String responsibilityName, RuleContext outcome) {
        return responsibilitiesOf(role).stream()
                .filter(assigned -> assigned.name().equals(responsibilityName))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(
                        "role " + role.identifier() + " has no responsibility " + responsibilityName))
                .responsibility()
                .isSatisfiedBy(outcome);
    }

    private PartyIdentifier partyOf(PartyRoleIdentifier role, String side) {
        Objects.requireNonNull(role, side.isEmpty() ? "role" : side);
        String label = side.isEmpty() ? "role " : side + " role ";
        PartyIdentifier party = findRole(role)
                .orElseThrow(() -> new NoSuchElementException("no " + label + role.identifier()))
                .party();
        if (findPartyByPartyRoleIdentifier(role).isEmpty()) {
            throw new NoSuchElementException("the " + label.strip() + "'s party " + party.identifier()
                    + " no longer exists");
        }
        return party;
    }

    /** The party playing this role, if the role is known and its party still is. */
    Optional<Party> findPartyByPartyRoleIdentifier(PartyRoleIdentifier id);

    /** Every role this party plays, in the order assigned. */
    List<PartyRole> rolesOf(PartyIdentifier party);

    /** Every relationship this role is in, on either side, in the order formed. */
    List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role);
}
