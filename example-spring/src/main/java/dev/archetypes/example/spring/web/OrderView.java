package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderLine;
import dev.archetypes.partyrelationship.PartySummary;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An order in a response (§9.3): its parties by role, its lines and what it comes to.
 *
 * <p>Deliberately not the whole {@link Order}: its events hold the payments, and a payment may carry a card number,
 * so neither events nor payments appear here, only the {@linkplain Order#amountPaid() amount paid}. Parties are
 * shown by identifier and name, without the addresses their summaries hold. Amounts are the library's, unrounded;
 * they are {@code null} while the order has no lines or charges, and so no currency.
 */
public record OrderView(
        String id,
        String kind,
        String status,
        Instant dateCreated,
        String salesChannel,
        Map<String, PartyRef> parties,
        List<LineView> lines,
        MoneyView total,
        MoneyView amountPaid,
        MoneyView balance,
        List<OrderStockView> stock) {

    static OrderView of(Order order) {
        return of(order, List.of());
    }

    static OrderView of(Order order, List<OrderStock.ProductStock> stock) {
        Map<String, PartyRef> parties = new LinkedHashMap<>();
        order.parties().forEach((role, summary) -> parties.put(role.name(), PartyRef.of(summary)));
        boolean priced = !order.lines().isEmpty() || !order.charges().isEmpty();
        return new OrderView(order.id().identifier(), order.kind().name(), order.status().name(),
                order.dateCreated(), order.salesChannel(), parties,
                order.lines().stream().map(line -> LineView.of(order, line)).toList(),
                priced ? MoneyView.of(order.discountedTotal()) : null,
                priced ? MoneyView.of(order.amountPaid()) : null,
                priced ? MoneyView.of(order.balance()) : null,
                stock.stream().map(OrderStockView::of).toList());
    }

    /** A party playing a role in the order: its identifier, if the summary has one, and its name. */
    public record PartyRef(String id, String name) {

        static PartyRef of(PartySummary summary) {
            return new PartyRef(summary.identifier() == null ? null : summary.identifier().identifier(),
                    summary.name());
        }
    }

    /** An order line (§9.5) and how many of it are still to come. */
    public record LineView(
            String id, String productType, String description, int numberOrdered, int numberOutstanding,
            MoneyView unitPrice) {

        static LineView of(Order order, OrderLine line) {
            return new LineView(line.id().identifier(), line.productType().identifier(), line.description(),
                    line.numberOrdered(), order.numberOutstanding(line.id()), MoneyView.of(line.unitPrice()));
        }
    }
}
