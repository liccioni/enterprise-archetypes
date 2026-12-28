package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.spring.inventory.OrderEventProcessed;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Orders and stock with the controller calling the stock directly (the default wiring). */
@SpringBootTest
class DirectWiringOrderStockApiTest extends OrderStockApiTest {

    @Test
    void publishesNoOrderEvents() throws Exception {
        open(salesOrder(widget(), 1));
        assertThat(events.stream(OrderEventProcessed.class)).isEmpty();
    }
}
