package dev.archetypes.example.spring;

import dev.archetypes.example.spring.inventory.OrderStockTrigger;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.money.Payment;
import dev.archetypes.order.AmendOrderLineEvent;
import dev.archetypes.order.AmendTermsAndConditionsEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.DiscountEvent;
import dev.archetypes.order.InvoiceEvent;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.PercentageDiscount;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds an order that shows the events past the basic lifecycle (Phase 17, ch 9). Bob orders three widgets and a
 * carry case from Acme; once the order is open, Acme sets the terms "Payment within 30 days", Bob adds a second case,
 * Acme gives a 10% loyal-customer discount and invoices what's due. The case isn't stock-tracked, which is why its
 * line can be amended while the widgets' stock is held.
 *
 * <p>Runs after {@link ServiceRunner}, under {@link WidgetSaleRunner}'s property, in one transaction.
 */
@Component
@org.springframework.core.annotation.Order(6)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class OrderEventsRunner implements CommandLineRunner {

    static final String CASE = "CASE-1";

    private final ProductCatalog catalog;
    private final PartyManager parties;
    private final OrderManager orders;
    private final OrderStockTrigger trigger;
    private final CurrencyRegistry currencies;

    OrderEventsRunner(ProductCatalog catalog, PartyManager parties, OrderManager orders, OrderStockTrigger trigger,
            CurrencyRegistry currencies) {
        this.catalog = catalog;
        this.parties = parties;
        this.orders = orders;
        this.trigger = trigger;
        this.currencies = currencies;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Instant now = Instant.now();
        Money casePrice = new Money(new BigDecimal("5.00"), currencies.currency("GBP"));
        ProductType carryCase = new ProductType(new ProductIdentifier(CASE), "Widget carry case",
                "a padded case for one widget", List.of(), List.of(), List.of(new Price(casePrice)));
        catalog.addProductType(carryCase);
        ProductType widget = catalog.findProductTypeByProductIdentifier(new ProductIdentifier("WIDGET-1"))
                .orElseThrow();

        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();
        Party bob = parties.findPartiesByName("Bob Jones").getFirst();
        PartySummary acmeSummary = new PartySummary(acme.id(), null, acme.name(), "1 Factory Lane, Sheffield", null,
                "hello@acme.example");
        PartySummary bobSummary = new PartySummary(bob.id(), null, bob.name(), "2 Mill Road, Manchester", null, null);
        OrderIdentifier orderId = OrderIdentifier.random();
        Order order = Order.salesOrder(orderId, now, "web")
                .withParty(PartySummaryRoleInOrder.VENDOR, acmeSummary)
                .withParty(PartySummaryRoleInOrder.PAYMENT_RECEIVER, acmeSummary)
                .withParty(PartySummaryRoleInOrder.ORDER_INITIATOR, bobSummary)
                .withParty(PartySummaryRoleInOrder.PURCHASER, bobSummary)
                .withOrderReceiver(new DeliveryReceiver(bobSummary, null))
                .withLine(line(1, widget, 3, widget.prices().getFirst().amount()))
                .withLine(line(2, carryCase, 1, casePrice));
        orders.addOrder(order);
        trigger.orderAdded(order);

        process(orderId, new OpenEvent(Authorization.NONE), now);
        process(orderId, new AmendTermsAndConditionsEvent(Authorization.NONE, null, "Payment within 30 days", null),
                now);
        process(orderId, new AmendOrderLineEvent(Authorization.NONE, "a second case", OrderLineIdentifier.of(2),
                line(2, carryCase, 2, casePrice), null, List.of()), now);
        process(orderId, new DiscountEvent(new Authorization(List.of(), now),
                List.of(new PercentageDiscount(new BigDecimal("10"), "loyal customer")), true), now);
        Money due = payable(orders.findOrder(orderId).orElseThrow().discountedTotal());
        process(orderId, new InvoiceEvent(Authorization.NONE, null, "INV-1",
                new OrderPayment(new Payment(due, null, null, now.plus(java.time.Duration.ofDays(30)), null, null)),
                null), now);
    }

    /** {@code amount} rounded half up to its currency's minor unit, as an invoice is (e.g. pence for GBP). */
    static Money payable(Money amount) {
        int digits = -amount.currency().ratioOfMinorUnitToMajorUnit().stripTrailingZeros().scale();
        return new Money(amount.amount().setScale(digits, java.math.RoundingMode.HALF_UP), amount.currency());
    }

    private void process(OrderIdentifier orderId, OrderEvent event, Instant now) {
        Order before = orders.findOrder(orderId).orElseThrow();
        trigger.eventProcessed(before, orders.process(orderId, event), event, now);
    }

    private static OrderLine line(int id, ProductType product, int quantity, Money unitPrice) {
        return new OrderLine(OrderLineIdentifier.of(id), product.id(), null, product.name(), null, quantity,
                unitPrice, null, null, List.of(new TaxOnLine("VAT", BigDecimal.ZERO, null)), List.of());
    }
}
