package dev.archetypes.example.spring.partyrelationship;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * A {@link PartyRelationshipManager} backed by JPA, looking parties up in the app's {@link PartyManager}. It behaves
 * as {@code InMemoryPartyRelationshipManager} does, as {@code JpaPartyRelationshipManagerTest} checks by rerunning
 * the in-memory manager's test cases against it: the same exceptions for the same misuse, roles and
 * relationships listed in the order recorded, and the first type used under a name the one that counts (§5.7).
 *
 * <p>Known gap against the in-memory manager: the order comes from {@code seq} columns read and incremented without
 * locking, so like the in-memory manager it assumes one writer.
 */
@Component
@Transactional
public class JpaPartyRelationshipManager implements PartyRelationshipManager {

    private final PartyManager parties;
    private final PartyRoleRepository roles;
    private final PartyRelationshipRepository relationships;
    private final PartyRoleTypeRepository roleTypes;
    private final PartyRelationshipTypeRepository relationshipTypes;

    JpaPartyRelationshipManager(PartyManager parties, PartyRoleRepository roles,
            PartyRelationshipRepository relationships, PartyRoleTypeRepository roleTypes,
            PartyRelationshipTypeRepository relationshipTypes) {
        this.parties = parties;
        this.roles = roles;
        this.relationships = relationships;
        this.roleTypes = roleTypes;
        this.relationshipTypes = relationshipTypes;
    }

    @Override
    public PartyRole assignRole(PartyIdentifier partyId, PartyRoleType type, RuleContext facts) {
        Objects.requireNonNull(partyId, "party");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(facts, "facts");
        Optional<PartyRoleTypeEntity> storedType = roleTypes.findById(type.name());
        if (storedType.isPresent() && !PartyRelationshipMapper.toRoleType(storedType.get()).equals(type)) {
            throw differentType("role", type.name());
        }
        Party party = parties.findPartyByPartyIdentifier(partyId)
                .orElseThrow(() -> new NoSuchElementException("no party " + partyId.identifier()));
        if (!type.canPlayRole(party)) {
            throw new RuleViolationException("§5.7", party.name() + " is " + article(party) + " and can't play "
                    + type.name());
        }
        requireMet(type.requirementsForRole(), facts, type.name());
        PartyRole role = new PartyRole(PartyRoleIdentifier.random(), partyId, type);
        PartyRoleEntity entity = PartyRelationshipMapper.toEntity(role,
                storedType.orElseGet(() -> roleTypes.save(PartyRelationshipMapper.toEntity(type))));
        entity.seq = roles.lastSeq() + 1;
        roles.save(entity);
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
        Optional<PartyRelationshipTypeEntity> storedType = relationshipTypes.findById(type.name());
        if (storedType.isPresent() && !PartyRelationshipMapper.toRelationshipType(storedType.get()).equals(type)) {
            throw differentType("relationship", type.name());
        }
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
        if (relationships.existsByClientRoleIdAndSupplierRoleIdAndTypeName(
                client.identifier(), supplier.identifier(), type.name())) {
            throw new IllegalArgumentException(type.name() + " between these roles is already recorded");
        }
        relationships.save(new PartyRelationshipEntity(relationships.lastSeq() + 1, client.identifier(),
                supplier.identifier(),
                storedType.orElseGet(() -> relationshipTypes.save(PartyRelationshipMapper.toEntity(type)))));
        return relationship;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartyRole> findRole(PartyRoleIdentifier id) {
        Objects.requireNonNull(id, "id");
        return roles.findById(id.identifier()).map(PartyRelationshipMapper::toRole);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Party> findPartyByPartyRoleIdentifier(PartyRoleIdentifier id) {
        return findRole(id).flatMap(role -> parties.findPartyByPartyIdentifier(role.party()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartyRole> rolesOf(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        return roles.findByPartyIdOrderBySeq(party.identifier()).stream().map(PartyRelationshipMapper::toRole).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartyRelationship> relationshipsOf(PartyRoleIdentifier role) {
        Objects.requireNonNull(role, "role");
        return relationships.findInvolving(role.identifier()).stream()
                .map(PartyRelationshipMapper::toRelationship)
                .toList();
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

    private static IllegalArgumentException differentType(String kind, String name) {
        return new IllegalArgumentException("a different " + kind + " type named " + name + " is already in use");
    }

    private static String article(Party party) {
        return switch (party.kind()) {
            case PERSON -> "a person";
            case ORGANIZATION -> "an organization";
        };
    }
}
