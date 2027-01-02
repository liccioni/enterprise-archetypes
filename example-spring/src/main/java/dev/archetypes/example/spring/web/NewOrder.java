package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.order.DeliveryReceiver;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderIdentifier;
import dev.archetypes.order.OrderLine;
import dev.archetypes.order.OrderLineIdentifier;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.order.TaxOnLine;
import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartyManager;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A draft order (§9.3): its kind, the parties by role and the order's receiver, each named by party identifier, and
 * lines naming a catalogued product type and a quantity. Each line is priced from the catalog at the cheapest price
 * the quantity earns now (§7.22), as a quote is; the description is the product's name.
 */
record NewOrder(
        String kind, String salesChannel, Map<String, String> parties, String orderReceiver, List<NewLine> lines) {

    record NewLine(String productType, int quantity, List<NewTax> taxes) {}

    record NewTax(String type, BigDecimal rate) {}

    Order toOrder(PartyManager partyManager, ProductCatalog catalog, Instant now) {
        OrderIdentifier id = OrderIdentifier.random();
        Order order = switch (String.valueOf(kind)) {
            case "SALES" -> Order.salesOrder(id, now, salesChannel);
            case "PURCHASE" -> Order.purchaseOrder(id, now, salesChannel);
            default -> throw new IllegalArgumentException("kind must be SALES or PURCHASE: " + kind);
        };
        if (parties != null) {
            for (Map.Entry<String, String> party : parties.entrySet()) {
                order = order.withParty(PartySummaryRoleInOrder.valueOf(party.getKey()),
                        summary(partyManager, party.getValue()));
            }
        }
        if (orderReceiver != null) {
            order = order.withOrderReceiver(new DeliveryReceiver(summary(partyManager, orderReceiver), null));
        }
        List<NewLine> requested = lines == null ? List.of() : lines;
        for (int i = 0; i < requested.size(); i++) {
            order = order.withLine(line(OrderLineIdentifier.of(i + 1), requested.get(i), catalog, now));
        }
        return order;
    }

    /**
     * The party as the order records it (§9.5): its name, its first postal address, which a summary needs, and its
     * first telephone number and email address if it has them.
     */
    static PartySummary summary(PartyManager partyManager, String partyId) {
        Party party = partyManager.findPartyByPartyIdentifier(new PartyIdentifier(partyId))
                .orElseThrow(() -> new IllegalArgumentException("no party " + partyId));
        String postal = first(party, GeographicAddress.class)
                .orElseThrow(() -> new IllegalArgumentException("party " + partyId + " has no postal address"));
        return new PartySummary(party.id(), null, party.name(), postal,
                first(party, TelecomAddress.class).orElse(null), first(party, EmailAddress.class).orElse(null));
    }

    private static Optional<String> first(Party party, Class<? extends Address> kind) {
        return party.addresses().stream().map(AddressProperties::address).filter(kind::isInstance)
                .map(Address::address).findFirst();
    }

    static OrderLine line(OrderLineIdentifier lineId, NewLine line, ProductCatalog catalog, Instant now) {
        String productId = Requests.required(line.productType(), "productType");
        ProductType type = catalog.findProductTypeByProductIdentifier(new ProductIdentifier(productId))
                .orElseThrow(() -> new IllegalArgumentException("no product type " + productId));
        if (line.quantity() < 1) {
            throw new IllegalArgumentException("quantity must be at least 1: " + line.quantity());
        }
        RuleContext ordering = RuleContext.named("ordering " + line.quantity())
                .withVariable(ProductController.QUANTITY_ORDERED, BigDecimal.valueOf(line.quantity()));
        Price price = type.pricesFor(ordering, now).stream().findFirst().orElseThrow(() ->
                new IllegalArgumentException("no price of " + productId + " applies to " + line.quantity()));
        List<TaxOnLine> taxes = line.taxes() == null ? List.of() : line.taxes().stream()
                .map(tax -> new TaxOnLine(tax.type(), tax.rate(), null)).toList();
        return new OrderLine(lineId, type.id(), null, type.name(), null, line.quantity(), price.amount(), null, null,
                taxes, List.of());
    }
}
