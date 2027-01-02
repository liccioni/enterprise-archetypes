package dev.archetypes.example.spring;

import dev.archetypes.crm.Action;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CrmRoleTypes;
import dev.archetypes.crm.CustomerCommunicationManager;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleType;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Seeds the demo's customer service (Phase 15, §6.6–6.7) after the widget sale and the employment: Bob, a customer,
 * rang to say his twelve widgets came a week late; Alice, a customer service representative, answered and has an
 * action to check the despatch date. Carol White is a second representative, so a case has someone to be reassigned
 * to.
 *
 * <p>Runs with {@link WidgetSaleRunner}, under the same property.
 */
@Component
@Order(3)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class CustomerServiceRunner implements CommandLineRunner {

    private final PartyManager parties;
    private final PartyRelationshipManager roles;
    private final CustomerCommunicationManager crm;

    CustomerServiceRunner(PartyManager parties, PartyRelationshipManager roles, CustomerCommunicationManager crm) {
        this.parties = parties;
        this.roles = roles;
        this.crm = crm;
    }

    @Override
    public void run(String... args) {
        // The types are the shop's migrations' (db/shop V11), found by name.
        PartyRoleType customer = roleType(CrmRoleTypes.CUSTOMER_NAME);
        PartyRoleType representative = roleType(CrmRoleTypes.CUSTOMER_SERVICE_REPRESENTATIVE_NAME);

        Party bob = parties.findPartiesByName("Bob Jones").getFirst();
        Party alice = parties.findPartiesByName("Alice Smith").getFirst();
        Person carol = new Person(PartyIdentifier.random(), PersonName.of("Carol", "White"), List.of(),
                IsoGender.FEMALE, null, null, List.of(), List.of(
                        new AddressProperties(new EmailAddress("carol.white@acme.example"), Set.of("work")),
                        new AddressProperties(phone("0161", "4960999"), Set.of("work"))));
        parties.addParty(carol);
        TelecomAddress alicePhone = phone("0161", "4960555");
        parties.addAddress(alice.id(), new AddressProperties(alicePhone, Set.of("work")));

        PartyRole bobAsCustomer = roles.assignRole(bob.id(), customer);
        PartyRole aliceAsRepresentative = roles.assignRole(alice.id(), representative);
        roles.assignRole(carol.id(), representative);

        Address bobPhone = bob.addresses().stream().map(AddressProperties::address)
                .filter(TelecomAddress.class::isInstance).findFirst().orElseThrow();
        Instant rang = Instant.parse("2026-12-14T09:30:00Z");
        Communication complaint = new Communication(CommunicationIdentifier.random(), bobAsCustomer.id(),
                aliceAsRepresentative.id(), Set.of(), bobPhone, alicePhone, rang, true,
                "My 12 widgets came a week late.", null, null, null, List.of());
        CustomerServiceCase opened = crm.openCase("Widgets arrived late", "Bob's order of 12 widgets",
                bobAsCustomer.id(), aliceAsRepresentative.id(), "high", "delivery", "When the widgets arrived",
                complaint);
        Communication reply = new Communication(CommunicationIdentifier.random(), aliceAsRepresentative.id(),
                bobAsCustomer.id(), Set.of(), alicePhone, bobPhone, rang.plusSeconds(600), false,
                "Sorry — I'll check when they were despatched.", null, complaint.id(), null, List.of());
        crm.addCommunication(opened.id(), "delivery", reply);
        crm.addAction(opened.id(), reply.id(), Action.pending("Check the despatch date", rang.plusSeconds(600)));
    }

    private PartyRoleType roleType(String name) {
        return roles.findRoleType(name).orElseThrow(() -> EmploymentRunner.notSeeded("role", name));
    }

    private static TelecomAddress phone(String area, String number) {
        return new TelecomAddress("44", null, area, number, null, "work");
    }
}
