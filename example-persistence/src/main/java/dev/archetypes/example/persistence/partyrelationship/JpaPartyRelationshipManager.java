package dev.archetypes.example.persistence.partyrelationship;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.AssignedResponsibility;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.data.domain.Sort;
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

    /**
     * A relationship as stored. The library gives a relationship no identity, so the order it was formed in, unique
     * here, stands in for one.
     */
    public record RecordedRelationship(long seq, PartyRelationship relationship) {}

    private final PartyManager parties;
    private final PartyRoleRepository roles;
    private final PartyRelationshipRepository relationships;
    private final PartyRoleTypeRepository roleTypes;
    private final PartyRelationshipTypeRepository relationshipTypes;
    private final PartyCapabilitiesRepository capabilities;
    private final AssignedResponsibilityRepository responsibilities;

    JpaPartyRelationshipManager(PartyManager parties, PartyRoleRepository roles,
            PartyRelationshipRepository relationships, PartyRoleTypeRepository roleTypes,
            PartyRelationshipTypeRepository relationshipTypes, PartyCapabilitiesRepository capabilities,
            AssignedResponsibilityRepository responsibilities) {
        this.parties = parties;
        this.roles = roles;
        this.relationships = relationships;
        this.roleTypes = roleTypes;
        this.relationshipTypes = relationshipTypes;
        this.capabilities = capabilities;
        this.responsibilities = responsibilities;
    }

    // The interface's default overloads, overridden only so they run in this class's transaction: a default method
    // isn't covered by the class-level @Transactional, and its call to the full overload wouldn't pass the proxy.

    @Override
    public PartyRole assignRole(PartyIdentifier party, PartyRoleType type) {
        return PartyRelationshipManager.super.assignRole(party, type);
    }

    @Override
    public PartyRelationship formRelationship(
            PartyRoleIdentifier client, PartyRoleIdentifier supplier, PartyRelationshipType type) {
        return PartyRelationshipManager.super.formRelationship(client, supplier, type);
    }

    @Override
    public AssignedResponsibility assignResponsibility(
            PartyRoleIdentifier role, String name, ValidityPeriod period, PartySignature assignedBy) {
        return PartyRelationshipManager.super.assignResponsibility(role, name, period, assignedBy);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean assess(PartyRoleIdentifier role, String responsibilityName, RuleContext outcome) {
        return PartyRelationshipManager.super.assess(role, responsibilityName, outcome);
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
        List<Responsibility> mandatory = type.mandatoryResponsibilities().stream()
                .sorted(Comparator.comparing(Responsibility::name))
                .toList();
        mandatory.forEach(responsibility -> requireMet(responsibility, facts, type));
        PartyRole role = new PartyRole(PartyRoleIdentifier.random(), partyId, type);
        PartyRoleEntity entity = PartyRelationshipMapper.toEntity(role,
                storedType.orElseGet(() -> roleTypes.save(PartyRelationshipMapper.toEntity(type))));
        entity.seq = roles.lastSeq() + 1;
        roles.saveAndFlush(entity);
        long seq = responsibilities.lastSeq();
        for (Responsibility responsibility : mandatory) {
            responsibilities.save(PartyRelationshipMapper.toEntity(new AssignedResponsibility(
                    responsibility, role.id(), true, ValidityPeriod.ALWAYS, null), ++seq));
        }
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
    public PartyRoleType defineRoleType(PartyRoleType type) {
        Objects.requireNonNull(type, "type");
        Optional<PartyRoleTypeEntity> stored = roleTypes.findById(type.name());
        if (stored.isEmpty()) {
            roleTypes.save(PartyRelationshipMapper.toEntity(type));
            return type;
        }
        PartyRoleType known = PartyRelationshipMapper.toRoleType(stored.get());
        if (!known.equals(type)) {
            throw differentType("role", type.name());
        }
        return known;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartyRoleType> findRoleType(String name) {
        Objects.requireNonNull(name, "name");
        return roleTypes.findById(name).map(PartyRelationshipMapper::toRoleType);
    }

    @Override
    public PartyRelationshipType defineRelationshipType(PartyRelationshipType type) {
        Objects.requireNonNull(type, "type");
        Optional<PartyRelationshipTypeEntity> stored = relationshipTypes.findById(type.name());
        if (stored.isEmpty()) {
            relationshipTypes.save(PartyRelationshipMapper.toEntity(type));
            return type;
        }
        PartyRelationshipType known = PartyRelationshipMapper.toRelationshipType(stored.get());
        if (!known.equals(type)) {
            throw differentType("relationship", type.name());
        }
        return known;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartyRelationshipType> findRelationshipType(String name) {
        Objects.requireNonNull(name, "name");
        return relationshipTypes.findById(name).map(PartyRelationshipMapper::toRelationshipType);
    }

    @Override
    public void recordCapabilities(Capabilities recorded) {
        Objects.requireNonNull(recorded, "capabilities");
        requireParty(recorded.party());
        capabilities.save(PartyRelationshipMapper.toEntity(recorded));
    }

    @Override
    @Transactional(readOnly = true)
    public Capabilities capabilitiesOf(PartyIdentifier party) {
        requireParty(party);
        return capabilities.findById(party.identifier())
                .map(PartyRelationshipMapper::toCapabilities)
                .orElseGet(() -> Capabilities.none(party));
    }

    @Override
    public AssignedResponsibility assignResponsibility(
            PartyRoleIdentifier roleId,
            String name,
            ValidityPeriod period,
            PartySignature assignedBy,
            RuleContext facts) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(facts, "facts");
        PartyRole role = requireRole(roleId, "");
        PartyRoleType type = role.type();
        Responsibility responsibility = type.findResponsibility(name)
                .filter(found -> !type.isMandatory(name))
                .orElseThrow(() -> new RuleViolationException("§5.8", type.name() + " has no optional responsibility "
                        + name + (type.isMandatory(name) ? "; it comes with the role" : "")));
        if (responsibilities.existsByRoleIdAndName(roleId.identifier(), name)) {
            throw new IllegalArgumentException("role " + roleId.identifier() + " already has responsibility " + name);
        }
        requireMet(responsibility, facts, type);
        AssignedResponsibility assigned = new AssignedResponsibility(responsibility, roleId, false, period, assignedBy);
        responsibilities.save(PartyRelationshipMapper.toEntity(assigned, responsibilities.lastSeq() + 1));
        return assigned;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignedResponsibility> responsibilitiesOf(PartyRoleIdentifier roleId) {
        PartyRole role = requireRole(roleId, "");
        List<AssignedResponsibility> held = responsibilities.findByRoleIdOrderBySeq(roleId.identifier()).stream()
                .map(entity -> PartyRelationshipMapper.toAssignedResponsibility(entity, role.type()))
                .toList();
        return Stream.concat(held.stream().filter(AssignedResponsibility::mandatory),
                held.stream().filter(assigned -> !assigned.mandatory())).toList();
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

    /** The roles of the named type, in the order assigned; none if no such type. */
    @Transactional(readOnly = true)
    public List<PartyRole> rolesOfType(String typeName) {
        Objects.requireNonNull(typeName, "typeName");
        return roles.findByTypeNameOrderBySeq(typeName).stream().map(PartyRelationshipMapper::toRole).toList();
    }

    /** Every role type known, by name. */
    @Transactional(readOnly = true)
    public List<PartyRoleType> roleTypes() {
        return roleTypes.findAll(Sort.by("name")).stream().map(PartyRelationshipMapper::toRoleType).toList();
    }

    /** Every relationship type known, by name. */
    @Transactional(readOnly = true)
    public List<PartyRelationshipType> relationshipTypes() {
        return relationshipTypes.findAll(Sort.by("name")).stream()
                .map(PartyRelationshipMapper::toRelationshipType)
                .toList();
    }

    /**
     * Every relationship any of the party's roles is in, on either side, newest first; a relationship between two
     * of its own roles is listed once. Unlike {@link #relationshipsOf(PartyRoleIdentifier)}, which lists one role's,
     * this needs the stored order, to sort across roles and to identify each relationship.
     */
    @Transactional(readOnly = true)
    public List<RecordedRelationship> relationshipsOfParty(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        return relationships.findInvolvingPartyNewestFirst(party.identifier()).stream()
                .map(entity -> new RecordedRelationship(entity.seq, PartyRelationshipMapper.toRelationship(entity)))
                .toList();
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
        Objects.requireNonNull(id, side.isEmpty() ? "role" : side);
        String label = side.isEmpty() ? "role " : side + " role ";
        return findRole(id).orElseThrow(() -> new NoSuchElementException("no " + label + id.identifier()));
    }

    private void requireParty(PartyIdentifier party) {
        Objects.requireNonNull(party, "party");
        if (parties.findPartyByPartyIdentifier(party).isEmpty()) {
            throw new NoSuchElementException("no party " + party.identifier());
        }
    }

    private static void requireMet(Responsibility responsibility, RuleContext facts, PartyRoleType type) {
        RuleSet requirements = responsibility.requirementsForResponsibility();
        if (requirements != null && !requirements.evaluate(facts).value()) {
            throw new RuleViolationException("§5.8", type.name() + " responsibility " + responsibility.name()
                    + " requirements not met: " + requirements.name());
        }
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
