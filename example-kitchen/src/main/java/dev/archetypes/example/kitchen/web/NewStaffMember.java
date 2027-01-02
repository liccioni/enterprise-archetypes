package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.PartyIdentifier;

/** The person to employ at a site. */
public record NewStaffMember(String party) {

    PartyIdentifier person() {
        return new PartyIdentifier(Requests.required(party, "party"));
    }
}
