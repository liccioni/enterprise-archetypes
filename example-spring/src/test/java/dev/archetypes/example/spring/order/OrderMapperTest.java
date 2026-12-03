package dev.archetypes.example.spring.order;

import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.order.OrderFixtures.CURRENCIES;
import static dev.archetypes.example.spring.order.OrderFixtures.id;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.order.Order;
import dev.archetypes.order.OrderStatus;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class OrderMapperTest {

    static Stream<Order> orders() {
        return Stream.of(OrderFixtures.salesDraft(), OrderFixtures.closedSalesOrder(),
                OrderFixtures.cancelledPurchaseOrder());
    }

    private static Order roundTrip(Order order) {
        return OrderMapper.toOrder(OrderMapper.toEntity(order, CURRENCIES), CURRENCIES);
    }

    @ParameterizedTest
    @MethodSource("orders")
    void roundTripsEveryField(Order order) {
        Order back = roundTrip(order);

        assertThat(back).isEqualTo(order);
        assertSameFields(back, order);
    }

    @Test
    @DisplayName("status, counts and money are derived from the trail, never stored (Decision 5)")
    void aClosedSalesOrderReportsTheSameDerivedState() {
        Order order = OrderFixtures.closedSalesOrder();

        Order back = roundTrip(order);

        assertThat(back.status()).isEqualTo(OrderStatus.CLOSED).isEqualTo(order.status());
        assertThat(back.numberDespatched(id(1))).isEqualTo(order.numberDespatched(id(1))).isEqualTo(10);
        assertThat(back.numberOutstanding(id(1))).isEqualTo(order.numberOutstanding(id(1))).isZero();
        assertThat(back.total()).isEqualTo(order.total());
        assertThat(back.amountInvoiced()).isEqualTo(order.amountInvoiced());
        assertThat(back.amountPaid()).isEqualTo(order.amountPaid());
        assertThat(back.balance()).isEqualTo(order.balance());
    }

    @Test
    void aCancelledPurchaseOrderReportsTheSameDerivedState() {
        Order order = OrderFixtures.cancelledPurchaseOrder();

        Order back = roundTrip(order);

        assertThat(back.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(back.numberReceived(id(1))).isEqualTo(order.numberReceived(id(1))).isEqualTo(5);
        assertThat(back.numberAccepted(id(1))).isEqualTo(order.numberAccepted(id(1))).isEqualTo(4);
        assertThat(back.numberOutstanding(id(1))).isEqualTo(order.numberOutstanding(id(1))).isEqualTo(1);
        assertThat(back.amountPaid()).isEqualTo(order.amountPaid());
        assertThat(back.balance()).isEqualTo(order.balance());
    }
}
