package dev.archetypes.example.persistence.web;

import dev.archetypes.party.Party;
import java.util.List;

/** A party as a row of the back office's table: who it is, its addresses and the names of the roles it plays. */
public record PartyRowView(
        String id, String kind, String name, String description, List<AddressView> addresses, List<String> roles) {

    static PartyRowView of(Party party, List<String> roles) {
        return new PartyRowView(party.id().identifier(), party.kind().name(), party.name(), party.description(),
                party.addresses().stream().map(AddressView::of).toList(), roles);
    }
}
