package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Checklists;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Kitchen checklists: each check a responsibility of the checklist's role type, shown with its rule. */
@RestController
@RequestMapping("/api/kitchen/checklists")
class ChecklistController {

    private final Checklists checklists;

    ChecklistController(Checklists checklists) {
        this.checklists = checklists;
    }

    @PostMapping
    ResponseEntity<ChecklistView> create(@RequestBody NewChecklist request) {
        ChecklistEntity checklist = checklists.create(request.site(), request.name(), request.windowStart(),
                request.windowEnd(), request.roleType(), request.checks());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(checklist.id()).toUri();
        return ResponseEntity.created(location).body(checklists.view(checklist.id()));
    }

    @GetMapping("/{id}")
    ChecklistView find(@PathVariable String id) {
        return checklists.view(id);
    }
}
