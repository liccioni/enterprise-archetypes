package dev.archetypes.example.persistence.partyrelationship;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PartyRelationshipMapperTest {

    @Test
    void roundTripsARoleTypeWithEveryField() {
        PartyRoleType type = RelationshipFixtures.CONTRACTOR;

        PartyRoleType back = PartyRelationshipMapper.toRoleType(PartyRelationshipMapper.toEntity(type));

        assertThat(back).isEqualTo(type);
        assertSameFields(back, type);
    }

    @Test
    void roundTripsASparseRoleType() {
        PartyRoleType type =
                new PartyRoleType("Employer", null, Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));

        assertThat(PartyRelationshipMapper.toRoleType(PartyRelationshipMapper.toEntity(type))).isEqualTo(type);
    }

    @Test
    void roundTripsARelationshipTypeWithEveryField() {
        PartyRelationshipType type = RelationshipFixtures.PARTNERSHIP;

        PartyRelationshipType back =
                PartyRelationshipMapper.toRelationshipType(PartyRelationshipMapper.toEntity(type));

        assertThat(back).isEqualTo(type);
        assertSameFields(back, type);
    }

    @Test
    void roundTripsASparseRelationshipType() {
        PartyRelationshipType type = new PartyRelationshipType("Employment", null,
                Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

        assertThat(PartyRelationshipMapper.toRelationshipType(PartyRelationshipMapper.toEntity(type)))
                .isEqualTo(type);
    }

    @Test
    void roundTripsARole() {
        PartyRole role = new PartyRole(new PartyRoleIdentifier("role-1"), new PartyIdentifier("alice"),
                RelationshipFixtures.EMPLOYEE);
        PartyRoleEntity entity =
                PartyRelationshipMapper.toEntity(role, PartyRelationshipMapper.toEntity(role.type()));

        PartyRole back = PartyRelationshipMapper.toRole(entity);

        assertThat(entity.id).isEqualTo("role-1");
        assertSameFields(back, role);
    }

    @Test
    void aStoredResponsibilityTheRoleTypeNoLongerDefinesIsAnError() {
        AssignedResponsibilityEntity entity =
                new AssignedResponsibilityEntity(1, "role-1", "Sweep the floor", false, null, null, null);

        assertThatThrownBy(
                        () -> PartyRelationshipMapper.toAssignedResponsibility(entity, RelationshipFixtures.EMPLOYEE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("role type Employee no longer defines responsibility Sweep the floor");
    }
}
