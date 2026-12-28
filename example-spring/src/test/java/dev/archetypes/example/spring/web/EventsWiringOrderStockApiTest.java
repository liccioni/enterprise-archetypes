package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.spring.inventory.OrderEventProcessed;
import dev.archetypes.order.OpenEvent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Orders and stock with the controller publishing an application event that a listener applies to stock. */
@SpringBootTest(properties = "archetypes.inventory.wiring=events")
class EventsWiringOrderStockApiTest extends OrderStockApiTest {

    @Test
    void publishesAnEventPerProcessedOrderEvent() throws Exception {
        var order = salesOrder(widget(), 1);
        open(order);
        assertThat(events.stream(OrderEventProcessed.class))
                .singleElement()
                .satisfies(published -> {
                    assertThat(published.after().id().identifier()).isEqualTo(id(order));
                    assertThat(published.event()).isInstanceOf(OpenEvent.class);
                });
    }
}
