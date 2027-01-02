package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * A role type as the API shows it (§5.6–5.8). Rule sets are written as {@link RuleSetJson} writes them for the
 * database; responsibilities are listed by name.
 */
record RoleTypeView(
        String name,
        String description,
        List<String> playedBy,
        JsonNode requirements,
        List<ResponsibilityView> mandatory,
        List<ResponsibilityView> optional) {

    record ResponsibilityView(String name, String description, JsonNode conditions, JsonNode requirements) {

        static ResponsibilityView of(Responsibility responsibility) {
            return new ResponsibilityView(responsibility.name(), responsibility.description(),
                    rules(responsibility.conditionsOfSatisfaction()), rules(responsibility.requirementsForResponsibility()));
        }
    }

    static RoleTypeView of(PartyRoleType type) {
        return new RoleTypeView(type.name(), type.description(),
                type.constraints().stream().map(constraint -> constraint.typeOfParty().name()).sorted().toList(),
                rules(type.requirementsForRole()),
                byName(type.mandatoryResponsibilities()), byName(type.optionalResponsibilities()));
    }

    static JsonNode rules(RuleSet rules) {
        return rules == null ? null : Json.read(RuleSetJson.toJson(rules));
    }

    private static List<ResponsibilityView> byName(Set<Responsibility> responsibilities) {
        return responsibilities.stream()
                .sorted(Comparator.comparing(Responsibility::name))
                .map(ResponsibilityView::of)
                .toList();
    }
}
