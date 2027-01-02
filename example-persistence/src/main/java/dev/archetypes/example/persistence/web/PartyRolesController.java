package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A party's capabilities (§5.9), the roles it plays and the relationships they are in (§5.3), through
 * {@link PartyRelationshipManager}.
 */
@RestController
@RequestMapping("/api/parties/{id}")
class PartyRolesController {

    /** The role type to give, by name. */
    record NewRole(String type) {}

    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    private final JpaPartyRelationshipManager store;

    PartyRolesController(PartyManager parties, PartyRelationshipManager manager, JpaPartyRelationshipManager store) {
        this.parties = parties;
        this.manager = manager;
        this.store = store;
    }

    /** Replaces the party's capabilities with the facts given. */
    @PutMapping("/capabilities")
    ObjectNode recordCapabilities(@PathVariable String id, @RequestBody JsonNode facts) {
        PartyIdentifier party = party(id);
        manager.recordCapabilities(new Capabilities(party, Facts.fromJson(facts, "capabilities of " + id)));
        return capabilities(id);
    }

    @GetMapping("/capabilities")
    ObjectNode capabilities(@PathVariable String id) {
        return Facts.toJson(manager.capabilitiesOf(party(id)).facts());
    }

    /**
     * Gives the party a role of the named type, with its mandatory responsibilities (§5.8), checking the
     * requirements against the party's capabilities (§5.9).
     */
    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    RoleView giveRole(@PathVariable String id, @RequestBody NewRole request) {
        String typeName = Requests.required(request.type(), "type");
        PartyIdentifier party = party(id);
        PartyRole role = manager.assignRole(party, RoleTypeController.type(manager, typeName));
        return RoleView.of(role, manager);
    }

    @GetMapping("/roles")
    List<RoleView> roles(@PathVariable String id) {
        return manager.rolesOf(party(id)).stream().map(role -> RoleView.of(role, manager)).toList();
    }

    /** Every relationship any of the party's roles is in, newest first, with both sides' roles and parties. */
    @GetMapping("/relationships")
    List<PartyRelationshipView> relationships(@PathVariable String id) {
        return store.relationshipsOfParty(party(id)).stream()
                .map(recorded -> PartyRelationshipView.of(recorded, manager, parties))
                .toList();
    }

    private PartyIdentifier party(String id) {
        PartyIdentifier party = new PartyIdentifier(id);
        if (parties.findPartyByPartyIdentifier(party).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no party " + id);
        }
        return party;
    }
}
