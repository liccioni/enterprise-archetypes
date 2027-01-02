package dev.archetypes.example.persistence.partyrelationship;

import dev.archetypes.party.PartyKind;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.Set;

/** The role and relationship types of the library's tests: Acme employs Alice. */
final class RelationshipFixtures {

    static final PartyRoleType EMPLOYER = new PartyRoleType("Employer", "employs people",
            Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    static final PartyRoleType EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
    static final PartyRelationshipType EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

    static final RuleSet ADULT = RuleSet.of("adult", Rule.builder("isAdult")
            .variable("age")
            .variable("minimumAge")
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO)
            .build());
    static final RuleSet SIGNED = RuleSet.of("signed",
            Rule.builder("contractIsSigned").proposition("contractSigned").build());

    static final PartyRoleType ADULT_EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)), ADULT);
    static final PartyRelationshipType SIGNED_EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")), SIGNED);

    /** Every field set, and more than one constraint, for the round trips. */
    static final PartyRoleType CONTRACTOR = new PartyRoleType("Contractor", "does work for a client",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON), new PartyRoleConstraint(PartyKind.ORGANIZATION)),
            ADULT);
    static final PartyRelationshipType PARTNERSHIP = new PartyRelationshipType("Partnership",
            "a signed partnership", Set.of(new PartyRelationshipConstraint("Employer", "Employee"),
                    new PartyRelationshipConstraint("Employee", "Employer")), SIGNED);

    static final Responsibility TIMESHEETS = new Responsibility("Keep timesheets", "every Friday",
            rules("on time", "timesheetsLate = 0"), null);
    static final Responsibility REVIEWS = new Responsibility("Review juniors", "twice a year",
            rules("enough reviews", "reviewsDone >= 4"), rules("senior", "seniority >= 3"));
    /** An Employee type that must be adult, keeps timesheets, and may review juniors (§5.8). */
    static final PartyRoleType RESPONSIBLE_EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)), rules("adult", "age >= 18"), Set.of(TIMESHEETS),
            Set.of(REVIEWS));

    static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }

    private RelationshipFixtures() {}
}
