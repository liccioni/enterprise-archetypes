package dev.archetypes.example.kitchen.web;

import java.time.LocalTime;
import java.util.List;

/**
 * A checklist to create at a site: its name, daily window (local times), the role type whose staff run it, and its
 * checks in order.
 */
public record NewChecklist(
        String site, String name, LocalTime windowStart, LocalTime windowEnd, String roleType, List<NewCheck> checks) {

    /** A check: its label, and the responsibility of the role type whose conditions are its rule. */
    public record NewCheck(String label, String responsibility) {}
}
