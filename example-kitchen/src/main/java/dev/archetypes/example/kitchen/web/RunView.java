package dev.archetypes.example.kitchen.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * A checklist run: its business date, who recorded it and when, whether that was after the window ended, the
 * readings (a number or a boolean each), the sign-off if given, and each check's result in the checklist's order.
 */
public record RunView(
        String id,
        String checklist,
        LocalDate businessDate,
        String recordedBy,
        String recordedByName,
        Instant recordedAt,
        boolean late,
        Map<String, Object> readings,
        String signedOffBy,
        String signedOffByName,
        Instant signedOffAt,
        List<CheckResultView> checks) {}
