package dev.archetypes.example.spring.web;

import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * A role type to define (§5.6–5.8): who may play it, rules a party must meet to play it, and its mandatory and
 * optional responsibilities. Rules are written in infix (§12.16), as product prices' are.
 */
record NewRoleType(
        String name,
        String description,
        List<PartyKind> playedBy,
        NewProduct.NewRule requirements,
        List<NewResponsibility> mandatory,
        List<NewResponsibility> optional) {

    /** A responsibility of the type: when it is fulfilled, and what a party must meet to be given it. */
    record NewResponsibility(
            String name, String description, NewProduct.NewRule conditions, NewProduct.NewRule requirements) {}

    PartyRoleType toRoleType() {
        Requests.required(name, "name");
        Set<PartyRoleConstraint> constraints = Requests.required(playedBy, "playedBy").stream()
                .map(PartyRoleConstraint::new)
                .collect(Collectors.toSet());
        return new PartyRoleType(name, description, constraints, Requests.ruleSet(requirements, "requirements"),
                responsibilities(mandatory, "mandatory"), responsibilities(optional, "optional"));
    }

    private static Set<Responsibility> responsibilities(List<NewResponsibility> given, String field) {
        if (given == null) {
            return Set.of();
        }
        return IntStream.range(0, given.size())
                .mapToObj(i -> responsibility(given.get(i), field + "[" + i + "]"))
                .collect(Collectors.toSet());
    }

    private static Responsibility responsibility(NewResponsibility given, String field) {
        Requests.required(given, field);
        return new Responsibility(Requests.required(given.name(), field + ".name"), given.description(),
                Requests.ruleSet(given.conditions(), field + ".conditions"),
                Requests.ruleSet(given.requirements(), field + ".requirements"));
    }
}
