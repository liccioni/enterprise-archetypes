package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.PartyIdentifier;

/** Who signs a run off. */
public record SignOff(String party) {

    PartyIdentifier signer() {
        return new PartyIdentifier(Requests.required(party, "party"));
    }
}
