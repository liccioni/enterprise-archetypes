package dev.archetypes.example.spring;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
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
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Tells the widget sale from the terminal story (Acme sells Bob twelve widgets at the volume price) through the
 * JPA-backed managers, printing numbered lines. Every value printed after a step is read back from the database,
 * so the lines show that what comes out equals what went in.
 *
 * <p>Runs only when {@value #ENABLED} is {@code true}; {@code ./gradlew :example-spring:bootRun} sets it.
 */
@Component
@org.springframework.core.annotation.Order(1)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class WidgetSaleRunner implements CommandLineRunner {

    /** The property that turns the runner on. */
    public static final String ENABLED = "archetypes.widget-sale.enabled";

    private static final RoundingPolicy PENCE = RoundingPolicy.round(2, 5);

    private final PartyManager parties;
    private final ProductCatalog catalog;
    private final OrderManager orders;
    private final CurrencyRegistry currencies;

    WidgetSaleRunner(PartyManager parties, ProductCatalog catalog, OrderManager orders, CurrencyRegistry currencies) {
        this.parties = parties;
        this.catalog = catalog;
        this.orders = orders;
        this.currencies = currencies;
    }

    @Override
    public void run(String... args) {
        Currency gbp = currencies.currency("GBP");

        Organization acme = new Organization(PartyIdentifier.random(), OrganizationName.of("Acme Ltd"), List.of(),
                "makes widgets", List.of(), List.of(
                        new AddressProperties(new GeographicAddress(List.of("1 Factory Lane"), "Sheffield", null,
                                "S1 2AB", IsoCountryCode.of("GB")), Set.of("head office")),
                        new AddressProperties(new EmailAddress("hello@acme.example"), Set.of("enquiries"))));
        Person bob = new Person(PartyIdentifier.random(), PersonName.of("Bob", "Jones"), List.of(), IsoGender.MALE,
                null, null, List.of(), List.of(
                        new AddressProperties(new GeographicAddress(List.of("2 Mill Road"), "Manchester", null,
                                "M1 1AA", IsoCountryCode.of("GB")), Set.of("home")),
                        new AddressProperties(new TelecomAddress("44", "0", "161", "4960123", null, "landline"),
                                Set.of("home"))));
        parties.addParty(acme);
        parties.addParty(bob);
        String acmeName = parties.findPartyByPartyIdentifier(acme.id()).orElseThrow().name();
        String bobName = parties.findPartyByPartyIdentifier(bob.id()).orElseThrow().name();
        System.out.println("1. Saved " + acmeName + " and " + bobName);

        RuleSet tenOrMore = RuleSet.of("volume discount", Rule.builder("tenOrMore")
                .variable("quantityOrdered").number(10)
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());
        Price list = new Price(new Money(new BigDecimal("2.50"), gbp));
        Price volume = new Price(new Money(new BigDecimal("2.25"), gbp), ValidityPeriod.ALWAYS, tenOrMore);
        catalog.addProductType(new ProductType(new ProductIdentifier("WIDGET-1"), "Widget", "a standard widget",
                List.of(), List.of(), List.of(list, volume)));
        Instant ordered = Instant.parse("2026-12-04T11:00:00Z");
        ProductType widget = catalog.findProductTypeByCatalogIdentifier("WIDGET-1").getFirst();
        System.out.println("2. Catalog lists " + widget.name() + " (" + widget.id().identifier() + "): "
                + money(cheapest(widget, 1, ordered).amount()) + " each, or "
                + money(cheapest(widget, 12, ordered).amount()) + " each for 10 or more");

        int quantity = 12;
        Price price = cheapest(widget, quantity, ordered);
        TaxOnLine vat = new TaxOnLine("VAT", new BigDecimal("17.5"), null);
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), widget.id(), null, widget.name(), null, quantity,
                price.amount(), null, null, List.of(vat), List.of());
        PartySummary acmeSummary = new PartySummary(acme.id(), null, acmeName, "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        PartySummary bobSummary = new PartySummary(bob.id(), null, bobName, "2 Mill Road, Manchester", null, null);
        OrderIdentifier orderId = OrderIdentifier.random();
        orders.addOrder(Order.salesOrder(orderId, ordered, "telephone")
                .withParty(PartySummaryRoleInOrder.VENDOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, acmeSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, bobSummary)
                .withParty(PartySummaryRoleInOrder.PURCHASER, bobSummary)
                .withOrderReceiver(new DeliveryReceiver(bobSummary, null))
                .withLine(line));
        Order opened = orders.process(orderId, new OpenEvent(Authorization.NONE));
        Money due = opened.total().round(PENCE);
        System.out.println("3. Sales order for " + bobName + " "
                + (opened.status() == OrderStatus.OPEN ? "opened" : "not opened") + ": " + quantity + " x "
                + widget.name() + " at " + money(price.amount()) + " + " + vat.taxationType() + " "
                + vat.taxationRate().toPlainString() + "% = " + money(due));

        Instant shipped = Instant.parse("2026-12-05T09:00:00Z");
        orders.process(orderId, new DespatchEvent(Authorization.NONE, "D-1", shipped, null,
                List.of(new DespatchLine(line.id(), quantity, List.of()))));
        PaymentCard card = new PaymentCard("Visa", "•••• 1111", "B JONES", // never a full card number (Phase 18a)
                Instant.parse("2028-12-31T23:59:59Z"), "2 Mill Road, Manchester", null, null, null);
        orders.process(orderId, new AcceptPaymentEvent(Authorization.NONE, null, null,
                new OrderPayment(new Payment(due, shipped, shipped, null, null, card))));
        orders.process(orderId, new CloseEvent(Authorization.NONE));

        Order reloaded = orders.findOrder(orderId).orElseThrow();
        Money balance = reloaded.discountedTotal().round(PENCE).subtract(reloaded.amountPaid());
        System.out.println("4. Reloaded order: " + reloaded.status().name().toLowerCase(java.util.Locale.ROOT) + ", "
                + reloaded.numberOutstanding(line.id()) + " outstanding, balance " + money(balance));
    }

    private static Price cheapest(ProductType type, int quantity, Instant at) {
        RuleContext ordering = RuleContext.named("ordering " + quantity)
                .withVariable("quantityOrdered", BigDecimal.valueOf(quantity));
        return type.pricesFor(ordering, at).getFirst();
    }

    private static String money(Money money) {
        return money.currency().majorUnitSymbol() + money.amount().setScale(2).toPlainString();
    }
}
