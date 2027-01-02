package dev.archetypes.example.spring.web;

import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.PartyIdentifier;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The orders a party plays a role in (§9.4), through {@link OrderManager}. The shop's half of {@code /api/parties}:
 * the parties themselves are served by the shared {@code PartyController}.
 */
@RestController
class PartyOrdersController {

    private final OrderManager orders;

    PartyOrdersController(OrderManager orders) {
        this.orders = orders;
    }

    @GetMapping("/api/parties/{id}/orders")
    List<OrderView> orders(@PathVariable String id, @RequestParam PartySummaryRoleInOrder role) {
        return orders.findOrders(new PartyIdentifier(id), role).stream().map(OrderView::of).toList();
    }
}
