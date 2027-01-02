package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Overview;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every site's checklists today. Reading it raises any missed-window alerts, once. */
@RestController
class OverviewController {

    private final Overview overview;

    OverviewController(Overview overview) {
        this.overview = overview;
    }

    @GetMapping("/api/kitchen/overview")
    OverviewView overview() {
        return overview.overview();
    }
}
