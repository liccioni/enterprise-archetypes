package dev.archetypes.partyrelationship;

import dev.archetypes.party.PartyKind;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.Set;

/** Role and relationship types shared by the tests: Acme employs Alice. */
final class Fixtures {

    static final PartyRoleType EMPLOYER = new PartyRoleType("Employer", "employs people",
            Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    static final PartyRoleType EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
    static final PartyRelationshipType EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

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

    private Fixtures() {}
}
