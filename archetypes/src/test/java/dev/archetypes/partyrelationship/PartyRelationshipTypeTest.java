package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyKind;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartyRelationshipTypeTest {

    private static final PartyRoleType EMPLOYER =
            new PartyRoleType("Employer", null, Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    private static final PartyRoleType EMPLOYEE =
            new PartyRoleType("Employee", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)));

    private static final PartyRelationshipType EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

    @Test
    @DisplayName("§5.7 a relationship type allows only its listed role pairs")
    void onlyListedPairs() {
        assertThat(EMPLOYMENT.canFormRelationship(EMPLOYER, EMPLOYEE)).isTrue();
        assertThat(EMPLOYMENT.canFormRelationship(EMPLOYEE, EMPLOYER)).isFalse();
        assertThat(EMPLOYMENT.canFormRelationship(EMPLOYER, EMPLOYER)).isFalse();
    }

    @Test
    @DisplayName("§5.7 any of a relationship type's constraints can allow a pair")
    void anyConstraintAllows() {
        PartyRoleType contractor =
                new PartyRoleType("Contractor", null, Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRelationshipType engagement = new PartyRelationshipType("Engagement", null, Set.of(
                new PartyRelationshipConstraint("Employer", "Employee"),
                new PartyRelationshipConstraint("Employer", "Contractor")));

        assertThat(engagement.canFormRelationship(EMPLOYER, EMPLOYEE)).isTrue();
        assertThat(engagement.canFormRelationship(EMPLOYER, contractor)).isTrue();
    }

    @Test
    @DisplayName("§5.6 a relationship type lists at least one role pair")
    void needsAConstraint() {
        assertThatThrownBy(() -> new PartyRelationshipType("Employment", null, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constraintNeedsBothRoleNames() {
        assertThatThrownBy(() -> new PartyRelationshipConstraint(null, "Employee"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("clientRoleTypeName");
        assertThatThrownBy(() -> new PartyRelationshipConstraint("Employer", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void canFormRelationshipRejectsNulls() {
        assertThatThrownBy(() -> EMPLOYMENT.canFormRelationship(null, EMPLOYEE))
                .isInstanceOf(NullPointerException.class);
    }
}
