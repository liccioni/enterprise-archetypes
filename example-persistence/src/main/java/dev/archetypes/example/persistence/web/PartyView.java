package dev.archetypes.example.persistence.web;

import dev.archetypes.party.Party;
import dev.archetypes.party.RegisteredIdentifier;
import java.util.List;

/**
 * A party in a response (§4.4): who it is and its addresses (§4.11–4.15). Preferences stay on the server.
 */
public record PartyView(
        String id, String kind, String name, String description, List<RegisteredIdentifierView> registeredIdentifiers,
        List<AddressView> addresses) {

    static PartyView of(Party party) {
        return new PartyView(party.id().identifier(), party.kind().name(), party.name(), party.description(),
                party.registeredIdentifiers().stream().map(RegisteredIdentifierView::of).toList(),
                party.addresses().stream().map(AddressView::of).toList());
    }

    /** An identifier an outside authority issued to the party (§4.7). */
    public record RegisteredIdentifierView(String identifier, String type, String registrationAuthority) {

        static RegisteredIdentifierView of(RegisteredIdentifier identifier) {
            return new RegisteredIdentifierView(identifier.identifier(), identifier.type(),
                    identifier.registrationAuthority());
        }
    }
}
