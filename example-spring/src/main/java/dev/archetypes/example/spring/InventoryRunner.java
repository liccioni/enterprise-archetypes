package dev.archetypes.example.spring;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.example.spring.inventory.OrderStockTrigger;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.RestockPolicy;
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
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds the demo's stock (Phase 16, §8) after the widget sale: Widgets become stock-tracked with twenty in stock
 * ({@code WIDGET-1-0001..0020}), a reservation can be cancelled only while the order is unpaid, and the stock needs
 * restocking when what is available plus what is on order falls below 25. Acme has an open purchase order with a
 * supplier, Northern Widget Works, for ten more.
 *
 * <p>Runs with {@link WidgetSaleRunner}, under the same property, in one transaction, so a failure leaves no half-seeded
 * stock.
 */
@Component
@org.springframework.core.annotation.Order(4)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class InventoryRunner implements CommandLineRunner {

    private final Inventory inventory;
    private final ProductCatalog catalog;
    private final PartyManager parties;
    private final OrderManager orders;
    private final OrderStock stock;
    private final OrderStockTrigger trigger;
    private final CurrencyRegistry currencies;

    InventoryRunner(Inventory inventory, ProductCatalog catalog, PartyManager parties, OrderManager orders,
            OrderStock stock, OrderStockTrigger trigger, CurrencyRegistry currencies) {
        this.inventory = inventory;
        this.catalog = catalog;
        this.parties = parties;
        this.orders = orders;
        this.stock = stock;
        this.trigger = trigger;
        this.currencies = currencies;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Instant now = Instant.now();
        ProductType widget = catalog.findProductTypeByCatalogIdentifier("WIDGET-1").getFirst();
        RuleSet unpaid = RuleSet.of("unpaid", RuleParser.parse("unpaid", "NOT paid"));
        RuleSet low = RuleSet.of("low", RuleParser.parse("low", "cover < reorderLevel"));
        inventory.addInventoryEntry(new InventoryEntry(widget, null, unpaid, new RestockPolicy(low,
                RuleContext.named("restock levels of WIDGET-1").withVariable("reorderLevel", BigDecimal.valueOf(25)))));
        stock.addInstances(widget.id(), 20, now);

        Organization supplier = new Organization(PartyIdentifier.random(), OrganizationName.of("Northern Widget Works"),
                List.of(), "supplies widgets", List.of(), List.of(
                        new AddressProperties(new GeographicAddress(List.of("9 Forge Street"), "Leeds", null,
                                "LS1 4DY", IsoCountryCode.of("GB")), Set.of("head office")),
                        new AddressProperties(new EmailAddress("orders@northernwidgets.example"), Set.of("orders"))));
        parties.addParty(supplier);
        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();
        PartySummary supplierSummary = new PartySummary(supplier.id(), null, "Northern Widget Works",
                "9 Forge Street, Leeds", null, "orders@northernwidgets.example");
        PartySummary acmeSummary = new PartySummary(acme.id(), null, acme.name(), "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        OrderLine line = new OrderLine(OrderLineIdentifier.of(1), widget.id(), null, widget.name(), null, 10,
                new Money(new BigDecimal("1.20"), currencies.currency("GBP")), null, null,
                List.of(new TaxOnLine("VAT", BigDecimal.ZERO, null)), List.of());
        OrderIdentifier orderId = OrderIdentifier.random();
        Order purchase = Order.purchaseOrder(orderId, now, "email")
                .withParty(PartySummaryRoleInOrder.VENDOR, supplierSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, supplierSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PURCHASER, acmeSummary)
                .withOrderReceiver(new DeliveryReceiver(acmeSummary, null))
                .withLine(line);
        orders.addOrder(purchase);
        trigger.orderAdded(purchase);
        OpenEvent open = new OpenEvent(Authorization.NONE);
        trigger.eventProcessed(purchase, orders.process(orderId, open), open, now);
    }
}
