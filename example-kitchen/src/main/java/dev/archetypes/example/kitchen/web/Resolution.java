package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.PartyIdentifier;

/** Who resolves an alert, and what they did about it. */
public record Resolution(String party, String note) {

    PartyIdentifier resolver() {
        return new PartyIdentifier(Requests.required(party, "party"));
    }
}
