package dev.archetypes.example.persistence.partyrelationship;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.support.LibraryJson;
import dev.archetypes.example.persistence.rule.RuleContextJson;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.partyrelationship.AssignedResponsibility;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleSet;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Maps party roles, relationships and their types to their entities and back. Pure functions; no Spring. */
public final class PartyRelationshipMapper {

    private PartyRelationshipMapper() {}

    public static PartyRoleTypeEntity toEntity(PartyRoleType type) {
        Objects.requireNonNull(type, "type");
        PartyRoleTypeEntity entity =
                new PartyRoleTypeEntity(type.name(), type.description(), toJson(type.requirementsForRole()));
        type.constraints().forEach(constraint -> entity.constraints.add(constraint.typeOfParty()));
        Stream.concat(type.mandatoryResponsibilities().stream(), type.optionalResponsibilities().stream())
                .sorted(Comparator.comparing(Responsibility::name))
                .forEach(responsibility -> entity.responsibilities.add(new ResponsibilityEmbeddable(
                        responsibility.name(), responsibility.description(), type.isMandatory(responsibility.name()),
                        toJson(responsibility.conditionsOfSatisfaction()),
                        toJson(responsibility.requirementsForResponsibility()))));
        return entity;
    }

    public static PartyRoleType toRoleType(PartyRoleTypeEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new PartyRoleType(entity.name, entity.description,
                entity.constraints.stream().map(PartyRoleConstraint::new).collect(Collectors.toSet()),
                fromJson(entity.requirements),
                responsibilities(entity, true),
                responsibilities(entity, false));
    }

    private static Set<Responsibility> responsibilities(PartyRoleTypeEntity entity, boolean mandatory) {
        return entity.responsibilities.stream()
                .filter(embeddable -> embeddable.mandatory == mandatory)
                .map(embeddable -> new Responsibility(embeddable.name, embeddable.description,
                        fromJson(embeddable.conditions), fromJson(embeddable.requirements)))
                .collect(Collectors.toSet());
    }

    /** A new entity for {@code assigned}; {@code seq} gives the order responsibilities were given in. */
    public static AssignedResponsibilityEntity toEntity(AssignedResponsibility assigned, long seq) {
        Objects.requireNonNull(assigned, "assigned");
        return new AssignedResponsibilityEntity(seq, assigned.role().identifier(), assigned.name(),
                assigned.mandatory(), assigned.period().validFrom(), assigned.period().validTo(),
                assigned.assignedBy() == null ? null : Json.write(LibraryJson.signature(assigned.assignedBy())));
    }

    /** The responsibility {@code entity} records, given to a role of {@code type}. */
    public static AssignedResponsibility toAssignedResponsibility(AssignedResponsibilityEntity entity,
            PartyRoleType type) {
        Objects.requireNonNull(entity, "entity");
        Responsibility responsibility = type.findResponsibility(entity.name)
                .orElseThrow(() -> new IllegalStateException("role type " + type.name()
                        + " no longer defines responsibility " + entity.name));
        return new AssignedResponsibility(responsibility, new PartyRoleIdentifier(entity.roleId), entity.mandatory,
                new ValidityPeriod(entity.validFrom, entity.validTo),
                entity.assignedBy == null ? null : LibraryJson.signature(Json.read(entity.assignedBy)));
    }

    public static PartyCapabilitiesEntity toEntity(Capabilities capabilities) {
        Objects.requireNonNull(capabilities, "capabilities");
        return new PartyCapabilitiesEntity(capabilities.party().identifier(),
                RuleContextJson.toJson(capabilities.facts()));
    }

    public static Capabilities toCapabilities(PartyCapabilitiesEntity entity) {
        Objects.requireNonNull(entity, "entity");
        return new Capabilities(new PartyIdentifier(entity.partyId), RuleContextJson.fromJson(entity.facts));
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
