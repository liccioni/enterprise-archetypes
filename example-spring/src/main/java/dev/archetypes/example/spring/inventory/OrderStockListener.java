package dev.archetypes.example.spring.inventory;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Applies published order events to stock, with the events wiring (Phase 16). A plain, synchronous
 * {@code @EventListener}, so it runs inside the publisher's transaction and a refusal rolls the order event back.
 */
@Component
class OrderStockListener {

    private final OrderStock stock;

    OrderStockListener(OrderStock stock) {
        this.stock = stock;
    }

    @EventListener
    void on(OrderAdded added) {
        stock.orderAdded(added.order());
    }

    @EventListener
    void on(OrderEventProcessed processed) {
        stock.eventProcessed(processed.before(), processed.after(), processed.event(), processed.at());
    }
}
