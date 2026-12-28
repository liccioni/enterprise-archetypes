package dev.archetypes.example.spring.inventory;

import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * The one place the order controller tells the stock what happened, wired as {@link StockWiring} says: a direct call
 * to {@link OrderStock}, or an application event for {@link OrderStockListener}.
 */
@Component
public class OrderStockTrigger {

    private final StockWiring wiring;
    private final OrderStock stock;
    private final ApplicationEventPublisher publisher;

    OrderStockTrigger(@Value("${" + StockWiring.PROPERTY + ":direct}") String wiring, OrderStock stock,
            ApplicationEventPublisher publisher) {
        this.wiring = StockWiring.parse(wiring);
        this.stock = stock;
        this.publisher = publisher;
    }

    public StockWiring wiring() {
        return wiring;
    }

    public void orderAdded(Order order) {
        if (wiring == StockWiring.EVENTS) {
            publisher.publishEvent(new OrderAdded(order));
        } else {
            stock.orderAdded(order);
        }
    }

    public void eventProcessed(Order before, Order after, OrderEvent event, Instant at) {
        if (wiring == StockWiring.EVENTS) {
            publisher.publishEvent(new OrderEventProcessed(before, after, event, at));
        } else {
            stock.eventProcessed(before, after, event, at);
        }
    }
}
