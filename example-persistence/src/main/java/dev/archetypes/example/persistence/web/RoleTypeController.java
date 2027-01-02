package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.partyrelationship.JpaPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.net.URI;
import java.util.List;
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

/** Role types and their responsibilities (§5.6–5.8), through {@link PartyRelationshipManager}. Create-only. */
@RestController
@RequestMapping("/api/role-types")
class RoleTypeController {

    private final PartyRelationshipManager manager;
    private final JpaPartyRelationshipManager store;

    RoleTypeController(PartyRelationshipManager manager, JpaPartyRelationshipManager store) {
        this.manager = manager;
        this.store = store;
    }

    /** Every role type known, by name. */
    @GetMapping
    List<RoleTypeView> list() {
        return store.roleTypes().stream().map(RoleTypeView::of).toList();
    }

    /** Defines a role type; a name already defined, with the same definition or not, is a 409. */
    @PostMapping
    ResponseEntity<RoleTypeView> define(@RequestBody NewRoleType request) {
        PartyRoleType type = request.toRoleType();
        if (manager.findRoleType(type.name()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "role type " + type.name() + " is already defined");
        }
        manager.defineRoleType(type);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{name}")
                .buildAndExpand(type.name()).toUri();
        return ResponseEntity.created(location).body(RoleTypeView.of(type));
    }

    @GetMapping("/{name}")
    RoleTypeView find(@PathVariable String name) {
        return RoleTypeView.of(type(manager, name));
    }

    static PartyRoleType type(PartyRelationshipManager manager, String name) {
        return manager.findRoleType(name)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no role type " + name));
    }
}
