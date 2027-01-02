package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.PartyIdentifier;
import java.time.DateTimeException;
import java.time.ZoneId;

/** A site to add: the business that runs it, the organization that is the site, and its time zone's id. */
public record NewSite(String business, String organization, String timeZone) {

    PartyIdentifier businessParty() {
        return new PartyIdentifier(Requests.required(business, "business"));
    }

    PartyIdentifier siteParty() {
        return new PartyIdentifier(Requests.required(organization, "organization"));
    }

    ZoneId zone() {
        try {
            return ZoneId.of(Requests.required(timeZone, "timeZone"));
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("no time zone " + timeZone, e);
        }
    }
}
