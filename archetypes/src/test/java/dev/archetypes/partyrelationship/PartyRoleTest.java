package dev.archetypes.partyrelationship;

import static dev.archetypes.partyrelationship.Fixtures.EMPLOYEE;
import static dev.archetypes.partyrelationship.Fixtures.EMPLOYER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartyRoleTest {

    private static final PartyRoleIdentifier ROLE_ID = new PartyRoleIdentifier("role-1");
    private static final PartyIdentifier ALICE = new PartyIdentifier("alice");

    @Test
    @DisplayName("§5.3 a role is played by a party and has a type")
    void requiresEveryComponent() {
        assertThatThrownBy(() -> new PartyRole(null, ALICE, EMPLOYEE))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id");
        assertThatThrownBy(() -> new PartyRole(ROLE_ID, null, EMPLOYEE))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("party");
        assertThatThrownBy(() -> new PartyRole(ROLE_ID, ALICE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("type");
    }

    @Test
    @DisplayName("§5.3 two versions of a role with the same identifier are the same role")
    void equalityIsByIdentifier() {
        PartyRole a = new PartyRole(ROLE_ID, ALICE, EMPLOYEE);
        PartyRole b = new PartyRole(ROLE_ID, ALICE, EMPLOYER);

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(new PartyRole(new PartyRoleIdentifier("role-2"), ALICE, EMPLOYEE));
        assertThat(a).isNotEqualTo(ROLE_ID);
    }
}
