package dev.archetypes.example.spring;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyKind;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.partyrelationship.Capabilities;
import dev.archetypes.partyrelationship.PartyRelationshipConstraint;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRelationshipType;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleConstraint;
import dev.archetypes.partyrelationship.PartyRoleType;
import dev.archetypes.partyrelationship.Responsibility;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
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
 * Employee role comes with keeping timesheets and who, being senior enough, is also given reviewing juniors.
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
        PartyRoleType employer = manager.defineRoleType(new PartyRoleType("Employer", "employs people",
                Set.of(new PartyRoleConstraint(PartyKind.ORGANIZATION))));
        PartyRoleType employee = manager.defineRoleType(new PartyRoleType("Employee", "works for an employer",
                Set.of(new PartyRoleConstraint(PartyKind.PERSON)), rules("adult", "age >= 18"),
                Set.of(new Responsibility("Keep timesheets", "fill in the week's timesheet by Friday",
                        rules("on time", "timesheetsLate = 0"), null)),
                Set.of(new Responsibility("Review juniors", "review each junior's work twice a year",
                        rules("enough reviews", "reviewsDone >= 4"), rules("senior", "seniority >= 3")))));
        PartyRelationshipType employment = manager.defineRelationshipType(new PartyRelationshipType("Employment",
                "a person works for an organization", Set.of(new PartyRelationshipConstraint("Employer", "Employee"))));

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

    private static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }
}
