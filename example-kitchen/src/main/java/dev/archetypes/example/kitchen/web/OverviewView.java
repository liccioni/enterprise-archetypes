package dev.archetypes.example.kitchen.web;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Every kitchen site, by name, with today's checklists and their statuses, and its open alert count. */
public record OverviewView(List<SiteOverview> sites) {

    /** A site on its own today (its time zone's date), with its checklists by name. */
    public record SiteOverview(
            String id,
            String party,
            String name,
            String timeZone,
            LocalDate today,
            long openAlerts,
            List<ChecklistStatus> checklists) {}

    /**
     * A checklist's status today: {@code due}, {@code done}, {@code failed}, {@code late} or {@code missed}.
     * {@code lateAndFailed} is true for a late run with a failed check. {@code run} is today's run, or null.
     */
    public record ChecklistStatus(
            String id,
            String name,
            LocalTime windowStart,
            LocalTime windowEnd,
            String status,
            boolean lateAndFailed,
            String run) {}
}
