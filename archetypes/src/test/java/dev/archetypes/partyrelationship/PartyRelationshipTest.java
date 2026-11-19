package dev.archetypes.partyrelationship;

import static dev.archetypes.partyrelationship.Fixtures.EMPLOYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartyRelationshipTest {

    private static final PartyRoleIdentifier EMPLOYER_ROLE = new PartyRoleIdentifier("acme-employer");
    private static final PartyRoleIdentifier EMPLOYEE_ROLE = new PartyRoleIdentifier("alice-employee");

    @Test
    @DisplayName("§5.3 a relationship joins two different roles")
    void rejectsARoleRelatedToItself() {
        assertThatThrownBy(() -> new PartyRelationship(EMPLOYER_ROLE, EMPLOYER_ROLE, EMPLOYMENT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiresEveryComponent() {
        assertThatThrownBy(() -> new PartyRelationship(null, EMPLOYEE_ROLE, EMPLOYMENT))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("client");
        assertThatThrownBy(() -> new PartyRelationship(EMPLOYER_ROLE, null, EMPLOYMENT))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("supplier");
        assertThatThrownBy(() -> new PartyRelationship(EMPLOYER_ROLE, EMPLOYEE_ROLE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("type");
    }

    @Test
    void involvesEitherSide() {
        PartyRelationship employment = new PartyRelationship(EMPLOYER_ROLE, EMPLOYEE_ROLE, EMPLOYMENT);

        assertThat(employment.involves(EMPLOYER_ROLE)).isTrue();
        assertThat(employment.involves(EMPLOYEE_ROLE)).isTrue();
        assertThat(employment.involves(new PartyRoleIdentifier("other"))).isFalse();
    }

    @Test
    void isAValue() {
        assertThat(new PartyRelationship(EMPLOYER_ROLE, EMPLOYEE_ROLE, EMPLOYMENT))
                .isEqualTo(new PartyRelationship(EMPLOYER_ROLE, EMPLOYEE_ROLE, EMPLOYMENT));
    }
}
