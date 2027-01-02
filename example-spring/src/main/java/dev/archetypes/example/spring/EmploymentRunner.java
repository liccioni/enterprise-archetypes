package dev.archetypes.example.spring;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Seeds the demo's roles and responsibilities (§5.8–5.9) after the widget sale: Acme employs Alice Smith, whose
 * Employee role comes with keeping timesheets and who, being senior enough, is also given reviewing juniors. The
 * Employer, Employee and Employment types are reference data the shop's migrations seed; this runner only uses them.
 *
 * <p>Runs with {@link WidgetSaleRunner}, under the same property.
 */
@Component
@Order(2)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class EmploymentRunner implements CommandLineRunner {

    private final PartyManager parties;
    private final PartyRelationshipManager manager;

    EmploymentRunner(PartyManager parties, PartyRelationshipManager manager) {
        this.parties = parties;
        this.manager = manager;
    }

    @Override
    public void run(String... args) {
        // The types are the shop's migrations' (db/shop V11), found by name.
        PartyRoleType employer = roleType("Employer");
        PartyRoleType employee = roleType("Employee");
        PartyRelationshipType employment = manager.findRelationshipType("Employment")
                .orElseThrow(() -> notSeeded("relationship", "Employment"));

        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();
        Person alice = new Person(PartyIdentifier.random(), PersonName.of("Alice", "Smith"), List.of(),
                IsoGender.FEMALE, null, null, List.of(), List.of(
                        new AddressProperties(new GeographicAddress(List.of("3 Forge Street"), "Sheffield", null,
                                "S2 4CD", IsoCountryCode.of("GB")), Set.of("home"))));
        parties.addParty(alice);
        manager.recordCapabilities(new Capabilities(alice.id(), RuleContext.named("Alice's skills")
                .withVariable("age", BigDecimal.valueOf(34))
                .withVariable("seniority", BigDecimal.valueOf(5))));

        PartyRole acmeAsEmployer = manager.assignRole(acme.id(), employer);
        PartyRole aliceAsEmployee = manager.assignRole(alice.id(), employee);
        manager.formRelationship(acmeAsEmployer.id(), aliceAsEmployee.id(), employment);
        manager.assignResponsibility(aliceAsEmployee.id(), "Review juniors", ValidityPeriod.ALWAYS,
                new PartySignature(acme.id(), Instant.now(), "annual review", null));
    }

    private PartyRoleType roleType(String name) {
        return manager.findRoleType(name).orElseThrow(() -> notSeeded("role", name));
    }

    static IllegalStateException notSeeded(String kind, String name) {
        return new IllegalStateException(
                "no " + kind + " type named " + name + ": the shop's migrations (db/shop) seed it");
    }
}
