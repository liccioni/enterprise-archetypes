package dev.archetypes.example.terminal;

import dev.archetypes.common.Country;
import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.InMemoryPartyManager;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.partyrelationship.InMemoryPartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationship;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.io.PrintStream;
import java.util.List;
import java.util.Set;

/** Walks through registering Acme, hiring Alice, and a role the rules refuse. */
public final class Story {

    private Story() {}

    public static void main(String[] args) {
        run(System.out);
    }

    static void run(PrintStream out) {
        PartyManager parties = new InMemoryPartyManager();
        PartyRelationshipManager relationships = new InMemoryPartyRelationshipManager(parties);

        PartyRoleType employer = new PartyRoleType("Employer", "employs people",
                Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION)));
        PartyRoleType employee = new PartyRoleType("Employee", "works for an employer",
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)));
        PartyRelationshipType employment = new PartyRelationshipType("Employment", "a contract of employment",
                Set.of(new PartyRelationshipConstraint("Employer", "Employee")));

        Organization acme = new Organization(PartyIdentifier.random(), OrganizationName.of("Acme Ltd"), List.of(),
                "makes widgets", List.of(), List.of(
                        new AddressProperties(new GeographicAddress(List.of("1 Factory Lane"), "Sheffield", null,
                                "S1 2AB", new Country("GB", "United Kingdom")), Set.of("head office")),
                        new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"))));
        parties.addParty(acme);
        out.println("1. Registered organization " + acme.name() + ", " + acme.addresses().getFirst().address().address());

        Person alice = new Person(PartyIdentifier.random(), PersonName.of("Alice", "Smith"), List.of(),
                IsoGender.FEMALE, null, null, List.of(), List.of(new AddressProperties(
                        new TelecomAddress("44", "0", "114", "4960000", null, "mobile"), Set.of("personal"))));
        parties.addParty(alice);
        out.println("2. Registered person " + alice.name() + ", " + alice.addresses().getFirst().address().address());

        PartyRole acmeAsEmployer = relationships.assignRole(acme.id(), employer);
        out.println("3. " + acme.name() + " plays " + employer.name());

        PartyRole aliceAsEmployee = relationships.assignRole(alice.id(), employee);
        out.println("4. " + alice.name() + " plays " + employee.name());

        PartyRelationship hired = relationships.formRelationship(acmeAsEmployer.id(), aliceAsEmployee.id(), employment);
        out.println("5. " + hired.type().name() + " formed: " + describe(relationships, hired.client()) + " -> "
                + describe(relationships, hired.supplier()));

        try {
            relationships.assignRole(acme.id(), employee);
            out.println("6. Unexpectedly allowed " + acme.name() + " to play " + employee.name());
        } catch (RuleViolationException e) {
            out.println("6. Refused: " + e.getMessage());
        }
    }

    private static String describe(PartyRelationshipManager relationships, PartyRoleIdentifier roleId) {
        PartyRole role = relationships.findRole(roleId).orElseThrow();
        Party party = relationships.findPartyByPartyRoleIdentifier(roleId).orElseThrow();
        return party.name() + " (" + role.type().name() + ")";
    }
}
