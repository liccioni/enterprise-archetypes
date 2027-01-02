package dev.archetypes.example.spring;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.inventory.CapacityManagers;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.example.spring.inventory.OrderStockTrigger;
import dev.archetypes.example.spring.inventory.TwoWeeksAhead;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.money.Money;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds the demo's service stock (Phase 16b, §8.6–8.7) after the goods: Acme sells widget installation
 * ({@code INSTALL-1}) in two-hour slots at 10:00 and 14:00 UTC each weekday for the next four weeks, from tomorrow. The
 * capacity manager {@link TwoWeeksAhead} puts a slot on sale only within 14 days of its start, so about half are held
 * back. A booking can be cancelled only while unpaid, and Bob has booked one slot.
 *
 * <p>Runs with {@link WidgetSaleRunner}, under the same property, in one transaction.
 */
@Component
@org.springframework.core.annotation.Order(5)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class ServiceRunner implements CommandLineRunner {

    static final int WEEKS = 4;
    static final List<LocalTime> STARTS = List.of(LocalTime.of(10, 0), LocalTime.of(14, 0));
    static final Duration LENGTH = Duration.ofHours(2);

    private final Inventory inventory;
    private final ProductCatalog catalog;
    private final PartyManager parties;
    private final OrderManager orders;
    private final OrderStock stock;
    private final OrderStockTrigger trigger;
    private final CapacityManagers capacityManagers;
    private final CurrencyRegistry currencies;

    ServiceRunner(Inventory inventory, ProductCatalog catalog, PartyManager parties, OrderManager orders,
            OrderStock stock, OrderStockTrigger trigger, CapacityManagers capacityManagers,
            CurrencyRegistry currencies) {
        this.inventory = inventory;
        this.catalog = catalog;
        this.parties = parties;
        this.orders = orders;
        this.stock = stock;
        this.trigger = trigger;
        this.capacityManagers = capacityManagers;
        this.currencies = currencies;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Instant now = Instant.now();
        Money price = new Money(new BigDecimal("45.00"), currencies.currency("GBP"));
        ProductType product = new ProductType(new ProductIdentifier("INSTALL-1"), "Widget installation",
                "a two-hour visit to fit a widget", List.of(), List.of(), List.of(new Price(price)));
        catalog.addProductType(product);
        ServiceType installation = new ServiceType(product, ValidityPeriod.ALWAYS);
        RuleSet unpaid = RuleSet.of("unpaid", RuleParser.parse("unpaid", "NOT paid"));
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(installation, null, unpaid,
                capacityManagers.find(TwoWeeksAhead.NAME).orElseThrow()));

        LocalDate tomorrow = LocalDate.ofInstant(now, ZoneOffset.UTC).plusDays(1);
        for (LocalDate day = tomorrow; day.isBefore(tomorrow.plusWeeks(WEEKS)); day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            for (LocalTime start : STARTS) {
                stock.addSlots(installation, day.atTime(start).toInstant(ZoneOffset.UTC), LENGTH, LENGTH, 1, now);
            }
        }

        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();
        Party bob = parties.findPartiesByName("Bob Jones").getFirst();
        PartySummary acmeSummary = new PartySummary(acme.id(), null, acme.name(), "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        PartySummary bobSummary = new PartySummary(bob.id(), null, bob.name(), "2 Mill Road, Manchester", null, null);
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), product.id(), null, product.name(), null, 1, price,
                null, null, List.of(new TaxOnLine("VAT", BigDecimal.ZERO, null)), List.of());
        OrderIdentifier orderId = OrderIdentifier.random();
        Order booking = Order.salesOrder(orderId, now, "web")
                .withParty(PartySummaryRoleInOrder.VENDOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, acmeSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, bobSummary)
                .withParty(PartySummaryRoleInOrder.PURCHASER, bobSummary)
                .withOrderReceiver(new DeliveryReceiver(bobSummary, null))
                .withLine(line);
        orders.addOrder(booking);
        trigger.orderAdded(booking);
        OpenEvent open = new OpenEvent(Authorization.NONE);
        trigger.eventProcessed(booking, orders.process(orderId, open), open, now);
    }
}
