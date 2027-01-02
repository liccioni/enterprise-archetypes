package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Alerts;
import dev.archetypes.example.kitchen.Checklists;
import dev.archetypes.example.kitchen.KitchenDirectory;
import dev.archetypes.example.kitchen.store.SiteEntity;
import dev.archetypes.party.PartyIdentifier;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Kitchen sites and the staff employed at them. */
@RestController
@RequestMapping("/api/kitchen/sites")
class SiteController {

    private final KitchenDirectory directory;
    private final Checklists checklists;
    private final Alerts alerts;

    SiteController(KitchenDirectory directory, Checklists checklists, Alerts alerts) {
        this.directory = directory;
        this.checklists = checklists;
        this.alerts = alerts;
    }

    @PostMapping
    ResponseEntity<SiteView> add(@RequestBody NewSite request) {
        SiteEntity site = directory.addSite(request.businessParty(), request.siteParty(), request.zone());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(site.id()).toUri();
        return ResponseEntity.created(location).body(view(site));
    }

    /** Every site, by name. */
    @GetMapping
    List<SiteSummaryView> list() {
        return directory.sites().stream()
                .map(directory::summary)
                .sorted(Comparator.comparing(SiteSummaryView::name))
                .toList();
    }

    /** The site; reading it raises its missed-window alerts, once. */
    @GetMapping("/{id}")
    SiteView find(@PathVariable String id) {
        alerts.raiseMissed(id);
        return view(directory.site(id));
    }

    /** Employs the person at the site, giving them {@code Kitchen staff} if they don't hold it yet. */
    @PostMapping("/{id}/staff")
    @ResponseStatus(HttpStatus.CREATED)
    StaffView employ(@PathVariable String id, @RequestBody NewStaffMember request) {
        PartyIdentifier person = request.person();
        directory.employ(id, person);
        return directory.staffMember(person);
    }

    private SiteView view(SiteEntity site) {
        return SiteView.of(directory.summary(site), directory.staff(site.id()), checklists.ofSite(site.id()));
    }
}
