package dev.archetypes.example.spring.partyrelationship;

import dev.archetypes.example.spring.rule.RuleSetJson;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.rule.RuleSet;
import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Collectors;

/** Maps party roles, relationships and their types to their entities and back. Pure functions; no Spring. */
public final class PartyRelationshipMapper {

    private PartyRelationshipMapper() {}

    public static PartyRoleTypeEntity toEntity(PartyRoleType type) {
        Objects.requireNonNull(type, "type");
        PartyRoleTypeEntity entity =
                new PartyRoleTypeEntity(type.name(), type.description(), toJson(type.requirementsForRole()));
        type.constraints().forEach(constraint -> entity.constraints.add(constraint.typeOfParty()));
        return entity;
    }

    public static PartyRoleType toRoleType(PartyRoleTypeEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new PartyRoleType(entity.name, entity.description,
                entity.constraints.stream().map(PartyRoleConstraint::new).collect(Collectors.toSet()),
                fromJson(entity.requirements));
    }

    public static PartyRelationshipTypeEntity toEntity(PartyRelationshipType type) {
        Objects.requireNonNull(type, "type");
        PartyRelationshipTypeEntity entity = new PartyRelationshipTypeEntity(type.name(), type.description(),
                toJson(type.requirementsForRelationship()));
        type.constraints().stream()
                .sorted(Comparator.comparing(PartyRelationshipConstraint::clientRoleTypeName)
                        .thenComparing(PartyRelationshipConstraint::supplierRoleTypeName))
                .forEach(constraint -> entity.constraints.add(new RelationshipConstraintEmbeddable(
                        constraint.clientRoleTypeName(), constraint.supplierRoleTypeName())));
        return entity;
    }

    public static PartyRelationshipType toRelationshipType(PartyRelationshipTypeEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new PartyRelationshipType(entity.name, entity.description,
                entity.constraints.stream()
                        .map(constraint -> new PartyRelationshipConstraint(
                                constraint.clientRoleTypeName, constraint.supplierRoleTypeName))
                        .collect(Collectors.toSet()),
                fromJson(entity.requirements));
    }

    /** A new entity for {@code role}, of the stored {@code type}; its {@code seq} is left for the manager to set. */
    public static PartyRoleEntity toEntity(PartyRole role, PartyRoleTypeEntity type) {
        Objects.requireNonNull(role, "role");
        return new PartyRoleEntity(role.id().identifier(), role.party().identifier(), type);
    }

    public static PartyRole toRole(PartyRoleEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new PartyRole(new PartyRoleIdentifier(entity.id), new PartyIdentifier(entity.partyId),
                toRoleType(entity.type));
    }

    public static PartyRelationship toRelationship(PartyRelationshipEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new PartyRelationship(new PartyRoleIdentifier(entity.clientRoleId),
                new PartyRoleIdentifier(entity.supplierRoleId), toRelationshipType(entity.type));
    }

    private static String toJson(RuleSet rules) {
        return rules == null ? null : RuleSetJson.toJson(rules);
    }

    private static RuleSet fromJson(String json) {
        return json == null ? null : RuleSetJson.fromJson(json);
    }
}
