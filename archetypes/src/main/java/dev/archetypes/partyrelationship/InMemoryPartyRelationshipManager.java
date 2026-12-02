package dev.archetypes.partyrelationship;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A {@link PartyRelationshipManager} held in memory, looking parties up in a {@link PartyManager}.
 *
 * <p>Role and relationship types are matched by name (§5.7), so the first type used under a name is the one that
 * counts: a different type with the same name is refused rather than allowed to loosen the rules. Not thread-safe.
 */
public final class InMemoryPartyRelationshipManager implements PartyRelationshipManager {

    private final PartyManager parties;
    private final Map<PartyRoleIdentifier, PartyRole> roles = new LinkedHashMap<>();
    private final Set<PartyRelationship> relationships = new LinkedHashSet<>();
    private final Map<String, PartyRoleType> roleTypes = new HashMap<>();
    private final Map<String, PartyRelationshipType> relationshipTypes = new HashMap<>();

    public InMemoryPartyRelationshipManager(PartyManager parties) {
        this.parties = Objects.requireNonNull(parties, "parties");
    }

    @Override
    public PartyRole assignRole(PartyIdentifier partyId, PartyRoleType type, RuleContext facts) {
        Objects.requireNonNull(partyId, "party");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(facts, "facts");
        requireSameDefinition(roleTypes, type.name(), type, "role");
        Party party = parties.findPartyByPartyIdentifier(partyId)
                .orElseThrow(() -> new NoSuchElementException("no party " + partyId.identifier()));
        if (!type.canPlayRole(party)) {
            throw new RuleViolationException("§5.7", party.name() + " is " + article(party) + " and can't play "
                    + type.name());
        }
        requireMet(type.requirementsForRole(), facts, type.name());
        PartyRole role = new PartyRole(PartyRoleIdentifier.random(), partyId, type);
        roleTypes.putIfAbsent(type.name(), type);
        roles.put(role.id(), role);
        return role;
    }

    @Override
    public PartyRelationship formRelationship(
            PartyRoleIdentifier client,
            PartyRoleIdentifier supplier,
            PartyRelationshipType type,
            RuleContext facts) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(facts, "facts");
        requireSameDefinition(relationshipTypes, type.name(), type, "relationship");
        PartyRole clientRole = requireRole(client, "client");
        PartyRole supplierRole = requireRole(supplier, "supplier");
        requirePartyOf(clientRole, "client");
        requirePartyOf(supplierRole, "supplier");
        if (!type.canFormRelationship(clientRole.type(), supplierRole.type())) {
            throw new RuleViolationException("§5.7", type.name() + " doesn't allow " + clientRole.type().name()
                    + " as client and " + supplierRole.type().name() + " as supplier");
        }
        requireMet(type.requirementsForRelationship(), facts, type.name());
        PartyRelationship relationship = new PartyRelationship(client, supplier, type);
        // Not a book rule: the book gives relationships no identity, so recording one twice would be meaningless.
        if (relationships.contains(relationship)) {
            throw new IllegalArgumentException(type.name() + " between these roles is already recorded");
        }
        relationshipTypes.putIfAbsent(type.name(), type);
        relationships.add(relationship);
        return relationship;
    }

    @Override
    public Optional<PartyRole> findRole(PartyRoleIdentifier id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(roles.get(id));
    }

    @Override
    public Optional<Party> findPartyByPartyRoleIdentifier(PartyRoleIdentifier id) {
        return findRole(id).flatMap(role -> parties.findPartyByPartyIdentifier(role.party()));
    }

    @Override
    public List<PartyRole> rolesOf(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        return roles.values().stream().filter(role -> role.party().equals(party)).toList();
    }

    @Override
    public List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role) {
        Objects.requireNonNull(role, "role");
        return relationships.stream().filter(relationship -> relationship.involves(role)).toList();
    }

    private PartyRole requireRole(PartyRoleIdentifier id, String side) {
        Objects.requireNonNull(id, side);
        return findRole(id).orElseThrow(() -> new NoSuchElementException("no " + side + " role " + id.identifier()));
    }

    private void requirePartyOf(PartyRole role, String side) {
        if (parties.findPartyByPartyIdentifier(role.party()).isEmpty()) {
            throw new NoSuchElementException("the " + side + " role's party " + role.party().identifier()
                    + " no longer exists");
        }
    }

    private static void requireMet(RuleSet requirements, RuleContext facts, String typeName) {
        if (requirements != null && !requirements.evaluate(facts).value()) {
            throw new RuleViolationException("§5.7", typeName + " requirements not met: " + requirements.name());
        }
    }

    private static <T> void requireSameDefinition(Map<String, T> known, String name, T type, String kind) {
        T existing = known.get(name);
        if (existing != null && !existing.equals(type)) {
            throw new IllegalArgumentException("a different " + kind + " type named " + name + " is already in use");
        }
    }

    private static String article(Party party) {
        return switch (party.kind()) {
            case PERSON -> "a person";
            case ORGANIZATION -> "an organization";
        };
    }
}
