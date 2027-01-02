package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.MoneyView;
import dev.archetypes.order.Order;
import dev.archetypes.order.PartySummaryRoleInOrder;
import java.time.Instant;

/**
 * An order as a row of the back office's table: its status, who is purchasing and what it comes to before and after
 * discounts, each {@code null} while the order has no lines or charges, as in {@link OrderView}.
 */
public record OrderSummaryView(
        String id, String status, OrderView.PartyRef purchaser, MoneyView total, Instant dateCreated,
        MoneyView discountedTotal) {

    static OrderSummaryView of(Order order) {
        var purchaser = order.parties().get(PartySummaryRoleInOrder.PURCHASER);
        boolean priced = !order.lines().isEmpty() || !order.charges().isEmpty();
        return new OrderSummaryView(order.id().identifier(), order.status().name(),
                purchaser == null ? null : OrderView.PartyRef.of(purchaser),
                priced ? MoneyView.of(order.total()) : null, order.dateCreated(),
                priced ? MoneyView.of(order.discountedTotal()) : null);
    }
}
