package dev.archetypes.example.kitchen;

import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.util.Set;
import java.util.UUID;

/**
 * Parties and role types for the kitchen's tests. Tests in one Spring context share its database, so every name made
 * here carries a suffix of its own: a role type can't be defined twice with different definitions.
 */
public final class KitchenFixtures {

    private final PartyManager parties;
    private final PartyRelationshipManager manager;
    public final String suffix = UUID.randomUUID().toString().substring(0, 8);

    public KitchenFixtures(PartyManager parties, PartyRelationshipManager manager) {
        this.parties = parties;
        this.manager = manager;
    }

    public PartyIdentifier organization(String name) {
        PartyIdentifier id = PartyIdentifier.random();
        parties.addParty(Organization.of(id, OrganizationName.of(name + " " + suffix)));
        return id;
    }

    public PartyIdentifier person(String givenName, String familyName) {
        PartyIdentifier id = PartyIdentifier.random();
        parties.addParty(Person.of(id, PersonName.of(givenName, familyName + " " + suffix)));
        return id;
    }

    /**
     * An opening chef's role type: three checks with a rule each, a responsibility with no conditions and an
     * optional one with conditions, neither of which can be a check.
     */
    public PartyRoleType openingChef() {
        return manager.defineRoleType(new PartyRoleType("Opening chef " + suffix, "opens the kitchen",
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)), null,
                Set.of(new Responsibility("Check fridge", "the fridge is at or below 5C",
                                rules("fridge cold", "fridgeTemp <= 5"), null),
                        new Responsibility("Check freezer", "the freezer is at or below -18C",
                                rules("freezer cold", "freezerTemp <= -18"), null),
                        new Responsibility("Check hand wash", "the hand-wash station is stocked",
                                rules("hand wash stocked", "handWashStocked"), null),
                        new Responsibility("Greet suppliers", "say hello")),
                Set.of(new Responsibility("Train juniors", "shows a junior the opening checks",
                        rules("trained", "juniorsTrained >= 1"), null))));
    }

    public static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }
}
