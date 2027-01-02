package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import java.net.URI;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Relationship types (§5.6–5.7), through {@link PartyRelationshipManager}. Create-only; the role types a relationship
 * type names must already be defined, since the API always refers to types by name.
 */
@RestController
@RequestMapping("/api/relationship-types")
class RelationshipTypeController {

    private final PartyRelationshipManager manager;
    private final JpaPartyRelationshipManager store;

    RelationshipTypeController(PartyRelationshipManager manager, JpaPartyRelationshipManager store) {
        this.manager = manager;
        this.store = store;
    }

    /** Every relationship type known, by name. */
    @GetMapping
    List<RelationshipTypeView> list() {
        return store.relationshipTypes().stream().map(RelationshipTypeView::of).toList();
    }

    @PostMapping
    ResponseEntity<RelationshipTypeView> define(@RequestBody NewRelationshipType request) {
        PartyRelationshipType type = request.toRelationshipType();
        type.constraints().stream()
                .flatMap(c -> Stream.of(c.clientRoleTypeName(), c.supplierRoleTypeName()))
                .forEach(roleType -> RoleTypeController.type(manager, roleType));
        if (manager.findRelationshipType(type.name()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "relationship type " + type.name() + " is already defined");
        }
        manager.defineRelationshipType(type);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{name}")
                .buildAndExpand(type.name()).toUri();
        return ResponseEntity.created(location).body(RelationshipTypeView.of(type));
    }

    @GetMapping("/{name}")
    RelationshipTypeView find(@PathVariable String name) {
        return RelationshipTypeView.of(type(manager, name));
    }

    static PartyRelationshipType type(PartyRelationshipManager manager, String name) {
        return manager.findRelationshipType(name)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no relationship type " + name));
    }
}
