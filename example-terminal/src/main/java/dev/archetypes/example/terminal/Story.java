package dev.archetypes.example.terminal;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.crm.Action;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CrmRoleTypes;
import dev.archetypes.crm.CustomerCommunicationManager;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.InMemoryCustomerCommunicationManager;
import dev.archetypes.crm.Outcome;
import dev.archetypes.inventory.InMemoryInventory;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.Reservation;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationOutcome;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.money.PaymentCard;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.CloseEvent;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.DespatchEvent;
import dev.archetypes.order.DespatchLine;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.TaxOnLine;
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
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.InMemoryProductCatalog;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.quantity.Units;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Walks through registering Acme, hiring Alice, a role the rules refuse, costing Alice's first day, Alice
 * handling a customer's complaint as a case, Acme listing a widget with a volume price, and Bob ordering twelve.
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

        Person bob = handleComplaint(out, parties, relationships, alice);
        ProductCatalog catalog = listWidget(out, acme, gbp);
        sellWidgets(out, acme, bob, catalog.findProductTypeByCatalogIdentifier("WIDGET-1").getFirst());
    }

    private static ProductCatalog listWidget(PrintStream out, Organization acme, Currency gbp) {
        RuleSet tenOrMore = RuleSet.of("volume discount", Rule.builder("tenOrMore")
                .variable("quantityOrdered").variable("volumeThreshold")
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());
        Price list = new Price(new Money(new BigDecimal("2.50"), gbp));
        Price volume = new Price(new Money(new BigDecimal("2.25"), gbp), ValidityPeriod.ALWAYS, tenOrMore);
        ProductType widget = new ProductType(new ProductIdentifier("WIDGET-1"), "Widget", "a standard widget",
                List.of(), List.of(), List.of(list, volume));
        ProductCatalog catalog = new InMemoryProductCatalog();
        catalog.addProductType(widget);

        Instant today = Instant.parse("2026-12-04T09:00:00Z");
        ProductType listed = catalog.findProductTypeByCatalogIdentifier("WIDGET-1").getFirst();
        Price single = cheapest(listed, 1, today);
        Price bulk = cheapest(listed, 12, today);
        out.println("11. " + acme.name() + " lists " + widget.name() + " (" + widget.id().identifier() + "): "
                + gbp.symbol() + single.amount().amount().toPlainString() + " each, or " + gbp.symbol()
                + bulk.amount().amount().toPlainString() + " each for 10 or more");
        return catalog;
    }

    private static void sellWidgets(PrintStream out, Organization acme, Person bob, ProductType widget) {
        Instant stocked = Instant.parse("2026-12-04T10:00:00Z");
        Instant ordered = Instant.parse("2026-12-04T11:00:00Z");
        Instant shipped = Instant.parse("2026-12-05T09:00:00Z");
        PartySummary acmeSummary = new PartySummary(acme.id(), null, acme.name(), "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        PartySummary bobSummary = new PartySummary(bob.id(), null, bob.name(), "2 Mill Road, Manchester", null, null);

        Inventory inventory = new InMemoryInventory();
        for (int i = 0; i < 20; i++) {
            inventory.addProductInstance(new ProductInstance(SerialNumber.random(), widget, List.of(), null), stocked);
        }
        ReservationRequest request = new ReservationRequest(ReservationIdentifier.random(), widget.id(), ordered, 12,
                bobSummary, List.of(bobSummary), null);
        Reservation reservation = switch (inventory.makeReservation(request, ordered)) {
            case ReservationOutcome.Reserved reserved -> reserved.reservation();
            case ReservationOutcome.WaitListed waiting -> throw new IllegalStateException("not enough widgets");
        };
        out.println("12. " + acme.name() + " stocks " + inventory.productInstances(widget.id()).size()
                + " widgets and reserves " + reservation.instances().size() + " for " + bob.name());

        int quantity = reservation.instances().size();
        RuleContext ordering = RuleContext.named("Bob's order")
                .withVariable("quantityOrdered", BigDecimal.valueOf(quantity))
                .withVariable("volumeThreshold", BigDecimal.TEN);
        Price price = widget.pricesFor(ordering, ordered).getFirst();
        TaxOnLine vat = new TaxOnLine("VAT", new BigDecimal("17.5"), null);
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), widget.id(), null, widget.name(), null, quantity,
                price.amount(), null, null, List.of(vat), List.of());
        Order order = Order.salesOrder(OrderIdentifier.random(), ordered, "telephone")
                .withParty(PartySummaryRoleInOrder.VENDOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, acmeSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, bobSummary)
                .withParty(PartySummaryRoleInOrder.PURCHASER, bobSummary)
                .withOrderReceiver(new DeliveryReceiver(bobSummary, null))
                .withLine(line)
                .accept(new OpenEvent(Authorization.NONE));
        RoundingPolicy pence = RoundingPolicy.round(2, 5);
        Money due = order.total().round(pence);
        out.println("13. Sales order for " + bob.name() + " "
                + (order.status() == OrderStatus.OPEN ? "opened" : "not opened") + ": "
                + quantity + " x " + widget.name() + " at " + money(price.amount()) + " + " + vat.taxationType() + " "
                + vat.taxationRate().toPlainString() + "% = " + money(due));

        order = order.accept(new DespatchEvent(Authorization.NONE, "D-1", shipped, null,
                List.of(new DespatchLine(line.id(), quantity, List.of()))));
        inventory.fulfilReservation(reservation.id());
        PaymentCard card = new PaymentCard("Visa", "4111111111111111", "B JONES",
                Instant.parse("2028-12-31T23:59:59Z"), "2 Mill Road, Manchester", null, null, null);
        order = order.accept(new AcceptPaymentEvent(Authorization.NONE, null, null,
                new OrderPayment(new Payment(due, shipped, shipped, null, null, card))));
        Money balance = order.total().round(pence).subtract(order.amountPaid());
        out.println("14. Despatched " + order.numberDespatched(line.id()) + " widgets; " + bob.name() + " paid "
                + money(order.amountPaid()) + " by card; balance " + money(balance));

        order = order.accept(new CloseEvent(Authorization.NONE));
        out.println("15. Order " + order.status().name().toLowerCase());
    }

    private static String money(Money money) {
        return money.currency().majorUnitSymbol() + money.amount().setScale(2).toPlainString();
    }

    private static Price cheapest(ProductType type, int quantity, Instant at) {
        RuleContext ordering = RuleContext.named("ordering " + quantity)
                .withVariable("quantityOrdered", BigDecimal.valueOf(quantity))
                .withVariable("volumeThreshold", BigDecimal.TEN);
        return type.pricesFor(ordering, at).getFirst();
    }

    private static Person handleComplaint(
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
        return bob;
    }

    private static String describe(PartyRelationshipManager relationships, PartyRoleIdentifier roleId) {
        PartyRole role = relationships.findRole(roleId).orElseThrow();
        Party party = relationships.findPartyByPartyRoleIdentifier(roleId).orElseThrow();
        return party.name() + " (" + role.type().name() + ")";
    }
}
