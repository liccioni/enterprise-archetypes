package dev.archetypes.example.spring.order;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.order.OrderFixtures.CURRENCIES;
import static dev.archetypes.example.spring.order.OrderFixtures.card;
import static dev.archetypes.example.spring.order.OrderFixtures.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.Cash;
import dev.archetypes.money.Payment;
import dev.archetypes.order.AcceptPaymentEvent;
import dev.archetypes.order.Authorization;
import dev.archetypes.order.DiscountEvent;
import dev.archetypes.order.MakePaymentEvent;
import dev.archetypes.order.OpenEvent;
import dev.archetypes.order.OrderEvent;
import dev.archetypes.order.OrderPayment;
import dev.archetypes.order.PercentageDiscount;
import java.math.BigDecimal;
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

    @Test
    void anUnknownEventTypeIsRefused() {
        String json = OrderEventsJson.toJson(List.of(new OpenEvent(Authorization.NONE)), CURRENCIES)
                .replace("\"OpenEvent\"", "\"ReopenEvent\"");

        assertThatThrownBy(() -> OrderEventsJson.fromJson(json, CURRENCIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown order event type ReopenEvent");
    }

    @Test
    void aDiscountKeepsItsAmountsScaleAndKind() {
        String json = OrderEventsJson.toJson(List.of(new DiscountEvent(new Authorization(List.of(), OrderFixtures.T2),
                List.of(new PercentageDiscount(new BigDecimal("12.50"), "trade")), true)), CURRENCIES);

        assertThat(json).contains("\"type\":\"PercentageDiscount\"").contains("\"percentage\":\"12.50\"")
                .contains("\"add\":true");
    }

    @Test
    void anUnknownDiscountTypeIsRefused() {
        String json = OrderEventsJson.toJson(List.of(new DiscountEvent(new Authorization(List.of(), OrderFixtures.T2),
                List.of(new PercentageDiscount(BigDecimal.TEN, "trade")), true)), CURRENCIES)
                .replace("\"PercentageDiscount\"", "\"LoyaltyDiscount\"");

        assertThatThrownBy(() -> OrderEventsJson.fromJson(json, CURRENCIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown discount type LoyaltyDiscount");
    }

    @Test
    void anUnknownPaymentMethodIsRefused() {
        String json = OrderEventsJson.toJson(List.of(new MakePaymentEvent(Authorization.NONE, null, null,
                        new OrderPayment(new Payment(gbp("1"), null, null, null, null, new Cash())))), CURRENCIES)
                .replace("\"Cash\"", "\"Barter\"");

        assertThatThrownBy(() -> OrderEventsJson.fromJson(json, CURRENCIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown payment method type Barter");
    }

    @Test
    void anUnknownCardAccountIsRefused() {
        String json = OrderEventsJson.toJson(List.of(new AcceptPaymentEvent(Authorization.NONE, null, null,
                        new OrderPayment(new Payment(gbp("1"), null, null, null, null, card())))), CURRENCIES)
                .replace("\"CreditAccount\"", "\"StoreAccount\"");

        assertThatThrownBy(() -> OrderEventsJson.fromJson(json, CURRENCIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown card account type StoreAccount");
    }

    @Test
    void accountSnapshotsRoundTrip() {
        OrderPayment payment = new OrderPayment(new Payment(gbp("1")), "Acme sales ledger", "Bob current account");
        String json = OrderEventsJson.toJson(List.of(new AcceptPaymentEvent(Authorization.NONE, null, null,
                payment)), CURRENCIES);
        assertThat(json).contains("\"toAccount\":\"Acme sales ledger\"", "\"fromAccount\":\"Bob current account\"");

        List<OrderEvent> back = OrderEventsJson.fromJson(json, CURRENCIES);

        assertThat(((AcceptPaymentEvent) back.getFirst()).payment()).isEqualTo(payment);
    }

    @Test
    void aPaymentEventWrittenBeforeSnapshotsHasNone() {
        String older = """
                [{"type":"MakePaymentEvent","authorization":{"signatures":[],"dateAuthorized":null},
                  "line":null,"invoiceIdentifier":null,
                  "payment":{"amount":{"amount":"1","currency":"GBP"},"dateMade":null,"dateReceived":null,
                             "dateDue":null,"dateCleared":null,"method":null}}]
                """;

        List<OrderEvent> back = OrderEventsJson.fromJson(older, CURRENCIES);

        assertThat(((MakePaymentEvent) back.getFirst()).payment())
                .isEqualTo(new OrderPayment(new Payment(gbp("1"))));
    }

    @Test
    void aPaymentWithNoMethodFieldHasNoMethod() {
        Payment payment = new Payment(gbp("1"), null, null, null, null, null);
        String json = OrderEventsJson.toJson(List.of(new MakePaymentEvent(Authorization.NONE, null, null,
                new OrderPayment(payment))), CURRENCIES);
        String withoutMethod = json.replace(",\"method\":null", "");
        assertThat(withoutMethod).isNotEqualTo(json);

        List<OrderEvent> back = OrderEventsJson.fromJson(withoutMethod, CURRENCIES);

        assertThat(((MakePaymentEvent) back.getFirst()).payment().payment()).isEqualTo(payment);
        assertThat(((MakePaymentEvent) back.getFirst()).payment().payment().method()).isNull();
    }
}
