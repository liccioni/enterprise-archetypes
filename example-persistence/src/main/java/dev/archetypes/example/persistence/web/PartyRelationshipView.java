package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager.RecordedRelationship;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;

/**
 * A relationship in a party's list (§5.3): its type, and each side's role, role type and party. The library gives a
 * relationship no identifier and no validity, so {@code id} is the order it was formed in, and {@code validFrom} and
 * {@code validTo} are always null: they are in the shape so a period can be added without changing it.
 */
record PartyRelationshipView(String id, String type, Side client, Side supplier, Instant validFrom, Instant validTo) {

    /** One side of the relationship; {@code partyName} is null if the party no longer exists. */
    record Side(String role, String roleType, String party, String partyName) {

        static Side of(String relationship, PartyRoleIdentifier id, PartyRelationshipManager manager,
                PartyManager parties) {
            PartyRole role = manager.findRole(id).orElseThrow(() -> new IllegalStateException(
                    "relationship " + relationship + " names role " + id.identifier() + ", which doesn't exist"));
            return new Side(id.identifier(), role.type().name(), role.party().identifier(),
                    parties.findPartyByPartyIdentifier(role.party()).map(Party::name).orElse(null));
        }
    }

    static PartyRelationshipView of(RecordedRelationship recorded, PartyRelationshipManager manager,
            PartyManager parties) {
        var relationship = recorded.relationship();
        String id = String.valueOf(recorded.seq());
        return new PartyRelationshipView(id, relationship.type().name(),
                Side.of(id, relationship.client(), manager, parties),
                Side.of(id, relationship.supplier(), manager, parties), null, null);
    }
}
