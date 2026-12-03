package dev.archetypes.example.spring.order;

import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.order.OrderFixtures.CURRENCIES;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.order.OrderEvent;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderEventsJsonTest {

    @Test
    void everyKindOfEventRoundTrips() {
        List<OrderEvent> events = OrderFixtures.everyKindOfEvent();

        List<OrderEvent> back = OrderEventsJson.fromJson(OrderEventsJson.toJson(events, CURRENCIES), CURRENCIES);

        assertThat(back).containsExactlyElementsOf(events);
        assertSameFields(back, events);
    }

    @Test
    void theTrailsOfWholeOrdersRoundTrip() {
        for (var order : List.of(OrderFixtures.closedSalesOrder(), OrderFixtures.cancelledPurchaseOrder())) {
            List<OrderEvent> back =
                    OrderEventsJson.fromJson(OrderEventsJson.toJson(order.events(), CURRENCIES), CURRENCIES);
            assertThat(back).containsExactlyElementsOf(order.events());
        }
    }

    @Test
    void anEmptyTrailIsAnEmptyArray() {
        assertThat(OrderEventsJson.toJson(List.of(), CURRENCIES)).isEqualTo("[]");
        assertThat(OrderEventsJson.fromJson("[]", CURRENCIES)).isEmpty();
    }
}
