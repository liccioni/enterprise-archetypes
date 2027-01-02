package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.party.PartyIdentifier;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** A run to record: who recorded it, and each reading by name, a number or true or false. */
public record NewRun(String recordedBy, Map<String, JsonNode> readings) {

    PartyIdentifier recorder() {
        return new PartyIdentifier(Requests.required(recordedBy, "recordedBy"));
    }
}
