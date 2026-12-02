package dev.archetypes.example.terminal;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.RuleViolationException;
import dev.archetypes.crm.Action;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CrmRoleTypes;
import dev.archetypes.crm.CustomerCommunicationManager;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.InMemoryCustomerCommunicationManager;
import dev.archetypes.crm.Outcome;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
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
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.quantity.Units;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Walks through registering Acme, hiring Alice, a role the rules refuse, costing Alice's first day, and Alice
 * handling a customer's complaint as a case.
 */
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
                                "S1 2AB", IsoCountryCode.of("GB")), Set.of("head office")),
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

        Currency gbp = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));
        Quantity hours = new Quantity(new BigDecimal("7.5"), Units.MAN_HOUR);
        Money hourlyRate = new Money(new BigDecimal("18.37"), gbp);
        Money pay = hourlyRate.multiply(hours.amount());
        Money payRounded = pay.round(RoundingPolicy.round(2, 5));
        out.println("7. " + alice.name() + " logs " + hours.amount().toPlainString() + " " + hours.metric().name()
                + "s at " + gbp.symbol() + hourlyRate.amount().toPlainString() + " an hour: " + gbp.symbol()
                + payRounded.amount().toPlainString() + " (" + pay.amount().toPlainString() + " before rounding)");

        handleComplaint(out, parties, relationships, alice);
    }

    private static void handleComplaint(
            PrintStream out, PartyManager parties, PartyRelationshipManager relationships, Person alice) {
        CustomerCommunicationManager crm = new InMemoryCustomerCommunicationManager(relationships);
        TelecomAddress bobsPhone = new TelecomAddress("44", "0", "161", "4960123", null, "landline");
        TelecomAddress supportLine = new TelecomAddress("44", "0", "114", "4960999", null, "support line");
        Person bob = new Person(PartyIdentifier.random(), PersonName.of("Bob", "Jones"), List.of(), IsoGender.MALE,
                null, null, List.of(), List.of(new AddressProperties(bobsPhone, Set.of("home"))));
        parties.addParty(bob);
        PartyRole bobAsCustomer = relationships.assignRole(bob.id(), CrmRoleTypes.CUSTOMER);
        PartyRole aliceAsRepresentative =
                relationships.assignRole(alice.id(), CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE);

        Instant called = Instant.parse("2026-12-02T09:30:00Z");
        Communication call = new Communication(CommunicationIdentifier.random(), bobAsCustomer.id(),
                aliceAsRepresentative.id(), Set.of(), bobsPhone, supportLine, called, true,
                "Three widgets arrived damaged", null, null, null, List.of());
        CustomerServiceCase complaint = crm.openCase("Widgets arrived damaged", null, bobAsCustomer.id(),
                aliceAsRepresentative.id(), "high", "damaged delivery", null, call);
        out.println("8. " + describe(relationships, call.supplier()) + " phones "
                + describe(relationships, call.client()) + ": case \"" + complaint.title() + "\" opened");

        crm.addAction(complaint.id(), call.id(), Action.pending("Send replacement widgets", called));
        complaint = crm.recordOutcome(complaint.id(), call.id(), 0, new Outcome("Replacement sent", null, List.of()));
        Action action = complaint.thread("damaged delivery").orElseThrow().communications().getFirst().actions()
                .getFirst();
        out.println("9. Action \"" + action.description() + "\": " + action.actualOutcomes().stream()
                .map(Outcome::description).collect(Collectors.joining(" -> ")));

        complaint = crm.closeCase(complaint.id(), Instant.parse("2026-12-03T16:00:00Z"));
        out.println("10. Case \"" + complaint.title() + "\" " + (complaint.isOpen() ? "still open" : "closed"));
    }

    private static String describe(PartyRelationshipManager relationships, PartyRoleIdentifier roleId) {
        PartyRole role = relationships.findRole(roleId).orElseThrow();
        Party party = relationships.findPartyByPartyRoleIdentifier(roleId).orElseThrow();
        return party.name() + " (" + role.type().name() + ")";
    }
}
