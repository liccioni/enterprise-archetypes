package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Runs;
import dev.archetypes.example.kitchen.store.RunEntity;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Checklist runs: recording today's, listing a checklist's, and a manager signing one off. */
@RestController
@RequestMapping("/api/kitchen")
class RunController {

    private final Runs runs;

    RunController(Runs runs) {
        this.runs = runs;
    }

    @PostMapping("/checklists/{id}/runs")
    ResponseEntity<RunView> record(@PathVariable String id, @RequestBody NewRun request) {
        RunEntity run = runs.record(id, request.recorder(), request.readings());
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/kitchen/runs/{id}").buildAndExpand(run.id()).toUri()).body(runs.view(run.id()));
    }

    @GetMapping("/checklists/{id}/runs")
    List<RunView> ofChecklist(@PathVariable String id) {
        return runs.ofChecklist(id);
    }

    @GetMapping("/runs/{id}")
    RunView find(@PathVariable String id) {
        return runs.view(id);
    }

    @PostMapping("/runs/{id}/sign-off")
    RunView signOff(@PathVariable String id, @RequestBody SignOff request) {
        return runs.view(runs.signOff(id, request.signer()).id());
    }
}
