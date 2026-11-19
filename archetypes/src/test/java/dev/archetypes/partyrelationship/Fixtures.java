package dev.archetypes.partyrelationship;

import dev.archetypes.party.PartyKind;
import java.util.Set;

/** Role and relationship types shared by the tests: Acme employs Alice. */
final class Fixtures {

    static final PartyRoleType EMPLOYER = new PartyRoleType("Employer", "employs people",
            Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
    static final PartyRoleType EMPLOYEE = new PartyRoleType("Employee", "works for an employer",
            Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
    static final PartyRelationshipType EMPLOYMENT = new PartyRelationshipType("Employment", null,
            Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

    private Fixtures() {}
}
