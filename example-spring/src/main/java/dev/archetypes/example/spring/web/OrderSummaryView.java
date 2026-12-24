package dev.archetypes.example.spring.web;

import dev.archetypes.order.Order;
import dev.archetypes.order.PartySummaryRoleInOrder;
import java.time.Instant;

/**
 * An order as a row of the back office's table: its status, who is purchasing and what it comes to, which is
 * {@code null} while the order has no lines or charges, as in {@link OrderView}.
 */
public record OrderSummaryView(
        String id, String status, OrderView.PartyRef purchaser, MoneyView total, Instant dateCreated) {

    static OrderSummaryView of(Order order) {
        var purchaser = order.parties().get(PartySummaryRoleInOrder.PURCHASER);
        boolean priced = !order.lines().isEmpty() || !order.charges().isEmpty();
        return new OrderSummaryView(order.id().identifier(), order.status().name(),
                purchaser == null ? null : OrderView.PartyRef.of(purchaser),
                priced ? MoneyView.of(order.discountedTotal()) : null, order.dateCreated());
    }
}
