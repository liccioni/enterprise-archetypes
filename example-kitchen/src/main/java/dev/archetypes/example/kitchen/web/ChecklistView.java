package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.store.CheckEntity;
import dev.archetypes.example.kitchen.store.ChecklistEntity;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.partyrelationship.Responsibility;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;

/** A checklist: its window, the role type whose staff run it, and its checks in order, each with its rule. */
public record ChecklistView(
        String id,
        String site,
        String name,
        LocalTime windowStart,
        LocalTime windowEnd,
        String roleType,
        LocalDate createdOn,
        List<CheckView> checks) {

    /** {@code responsibility} finds the role type's responsibility a check names. */
    public static ChecklistView of(ChecklistEntity checklist, List<CheckEntity> checks,
            Function<String, Responsibility> responsibility) {
        return new ChecklistView(checklist.id(), checklist.siteId(), checklist.name(), checklist.windowStart(),
                checklist.windowEnd(), checklist.roleType(), checklist.createdOn(),
                checks.stream().map(check -> new CheckView(check.id(), check.position(), check.label(),
                        check.responsibility(),
                        RuleSetJson.node(responsibility.apply(check.responsibility()).conditionsOfSatisfaction())))
                        .toList());
    }
}
