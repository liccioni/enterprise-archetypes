package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager.RecordedRelationship;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.partyrelationship.InMemoryPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PartyRelationshipViewTest {

    /**
     * A stored relationship whose role is gone is a server fault, not a request the caller can fix, so it must not
     * be an {@link IllegalStateException}, which {@link RoleApiErrors} answers with 409.
     */
    @Test
    void aRelationshipNamingAMissingRoleIsAServerFault() {
        var parties = new InMemoryPartyManager();
        var manager = new InMemoryPartyRelationshipManager(parties);
        var type = new PartyRelationshipType("Employment", null,
                Set.of(new PartyRelationshipConstraint("Employee", "Employer")));
        var relationship = new PartyRelationship(new PartyRoleIdentifier("role-gone"),
                new PartyRoleIdentifier("role-also-gone"), type);

        assertThatThrownBy(() -> PartyRelationshipView.of(new RecordedRelationship(7, relationship), manager, parties))
                .isInstanceOf(DanglingRoleException.class)
                .isNotInstanceOf(IllegalStateException.class)
                .hasMessage("relationship 7 names role role-gone, which doesn't exist");
    }
}
