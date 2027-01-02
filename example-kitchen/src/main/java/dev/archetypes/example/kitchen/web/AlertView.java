package dev.archetypes.example.kitchen.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * An alert: its site and checklist, by id and name, its kind ({@code FAILED_CHECK} or {@code MISSED_WINDOW}) and
 * business date, the run that raised it with the labels of its failed checks (none for a missed window), when it was
 * raised, and whether it's open. The note is what it said when raised until someone resolves it, then theirs.
 */
public record AlertView(
        String id,
        String site,
        String siteName,
        String kind,
        String checklist,
        String checklistName,
        LocalDate businessDate,
        String run,
        List<String> failedChecks,
        Instant raisedAt,
        boolean open,
        Instant resolvedAt,
        String resolvedBy,
        String resolvedByName,
        String note) {}
