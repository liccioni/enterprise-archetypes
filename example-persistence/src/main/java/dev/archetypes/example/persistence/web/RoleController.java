package dev.archetypes.example.persistence.web;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

/**
 * Relationships between roles (§5.3, §5.7) and the responsibilities given to roles (§5.8), through
 * {@link PartyRelationshipManager}. Requirements are checked against the parties' recorded capabilities (§5.9).
 */
@RestController
class RoleController {

    /** A relationship to form, by role identifiers and relationship type name. */
    record NewRelationship(String client, String supplier, String type) {}

    /** Whether the outcome given fulfils the responsibility. */
    record Assessment(boolean satisfied) {}

    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    private final JpaPartyRelationshipManager roles;

    RoleController(PartyManager parties, PartyRelationshipManager manager, JpaPartyRelationshipManager roles) {
        this.parties = parties;
        this.manager = manager;
        this.roles = roles;
    }

    /** The roles of the type named, in the order assigned, each with the name of the party playing it. */
    @GetMapping("/api/roles")
    List<RoleSummaryView> rolesOfType(@RequestParam String type) {
        return roles.rolesOfType(type).stream()
                .map(role -> new RoleSummaryView(role.id().identifier(), role.type().name(),
                        role.party().identifier(), parties.findPartyByPartyIdentifier(role.party())
                                .orElseThrow().name()))
                .toList();
    }

    @PostMapping("/api/relationships")
    @ResponseStatus(HttpStatus.CREATED)
    RoleView.RelationshipView formRelationship(@RequestBody NewRelationship request) {
        String client = Requests.required(request.client(), "client");
        String supplier = Requests.required(request.supplier(), "supplier");
        String typeName = Requests.required(request.type(), "type");
        return RoleView.RelationshipView.of(manager.formRelationship(new PartyRoleIdentifier(client),
                new PartyRoleIdentifier(supplier), RelationshipTypeController.type(manager, typeName)));
    }

    /** Gives the role one of its type's optional responsibilities; signed now, by the party named, if one is. */
    @PostMapping("/api/roles/{id}/responsibilities")
    @ResponseStatus(HttpStatus.CREATED)
    AssignedResponsibilityView assignResponsibility(@PathVariable String id,
            @RequestBody NewResponsibilityAssignment request) {
        String name = Requests.required(request.name(), "name");
        if (request.reason() != null && request.signedBy() == null) {
            throw new IllegalArgumentException("a reason needs signedBy");
        }
        PartySignature signature = null;
        if (request.signedBy() != null) {
            PartyIdentifier signer = new PartyIdentifier(request.signedBy());
            if (parties.findPartyByPartyIdentifier(signer).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no party " + request.signedBy());
            }
            signature = new PartySignature(signer, Instant.now(), request.reason(), null);
        }
        return AssignedResponsibilityView.of(manager.assignResponsibility(new PartyRoleIdentifier(id), name,
                new ValidityPeriod(request.validFrom(), request.validTo()), signature));
    }

    @GetMapping("/api/roles/{id}/responsibilities")
    List<AssignedResponsibilityView> responsibilities(@PathVariable String id) {
        return manager.responsibilitiesOf(new PartyRoleIdentifier(id)).stream()
                .map(AssignedResponsibilityView::of)
                .toList();
    }

    /** Assesses a responsibility the role has against the outcome given, as facts (§5.8). */
    @PostMapping("/api/roles/{id}/responsibilities/{name}/assessment")
    Assessment assess(@PathVariable String id, @PathVariable String name, @RequestBody JsonNode outcome) {
        return new Assessment(manager.assess(new PartyRoleIdentifier(id), name,
                Facts.fromJson(outcome, "outcome of " + name)));
    }
}
