package dev.archetypes.example.kitchen.web;

import java.util.List;

/** A site with its staff and its checklists. */
public record SiteView(
        String id,
        String party,
        String name,
        String business,
        String businessName,
        String timeZone,
        List<StaffView> staff,
        List<ChecklistView> checklists) {

    static SiteView of(SiteSummaryView site, List<StaffView> staff, List<ChecklistView> checklists) {
        return new SiteView(site.id(), site.party(), site.name(), site.business(), site.businessName(),
                site.timeZone(), staff, checklists);
    }
}
