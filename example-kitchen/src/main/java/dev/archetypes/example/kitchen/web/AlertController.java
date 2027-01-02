package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Alerts;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Alerts across sites, open first, and resolving one with a note. Listing them raises missed-window alerts, once. */
@RestController
@RequestMapping("/api/kitchen/alerts")
class AlertController {

    private final Alerts alerts;

    AlertController(Alerts alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    List<AlertView> list(@RequestParam(required = false) String site, @RequestParam(required = false) Boolean open) {
        return alerts.list(site, open);
    }

    @PostMapping("/{id}/resolve")
    AlertView resolve(@PathVariable String id, @RequestBody Resolution request) {
        return alerts.view(alerts.resolve(id, request.resolver(), request.note()).id());
    }
}
