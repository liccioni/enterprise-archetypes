package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * With the demo on, Bob's showcase order shows the events past the basic lifecycle (Phase 17): terms, a line amended,
 * a loyal-customer discount and an invoice for what's due. Its own context, as in {@link InventoryRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=order-events-runner-test"})
@AutoConfigureMockMvc
class OrderEventsRunnerTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OrderManager orders;

    private Order showcase() {
        return orders.findOrders(ValidityPeriod.ALWAYS).stream()
                .filter(order -> order.lines().stream()
                        .anyMatch(line -> line.productType().identifier().equals(OrderEventsRunner.CASE)))
                .findFirst().orElseThrow();
    }

    @Test
    void bobsShowcaseOrderHasEveryKindOfAmendment() {
        Order order = showcase();
        assertThat(order.status()).isEqualTo(OrderStatus.OPEN);
        assertThat(order.parties().get(PartySummaryRoleInOrder.PURCHASER).name()).isEqualTo("Bob Jones");
        assertThat(order.termsAndConditions()).isEqualTo("Payment within 30 days");
        assertThat(order.discountedTotal().amount())
                .isEqualByComparingTo(order.total().amount().multiply(new BigDecimal("0.9")));
        assertThat(order.amountInvoiced().amount().stripTrailingZeros().scale()).isLessThanOrEqualTo(2);
        assertThat(order.amountInvoiced().amount())
                .isEqualByComparingTo(order.discountedTotal().amount().setScale(2, java.math.RoundingMode.HALF_UP));
        assertThat(mvc.get().uri("/api/orders/" + order.id().identifier())).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.history[*].type").asArray().containsExactly(
                            "Open", "AmendTermsAndConditions", "AmendOrderLine", "Discount", "Invoice");
                    assertThat(json).extractingPath("$.history[2].summary").asString()
                            .isEqualTo("Line 2 changed to 2 × Widget carry case");
                    assertThat(json).extractingPath("$.stock[0].state").isEqualTo("RESERVED");
                    assertThat(json).extractingPath("$.stock[0].serials").asArray().hasSize(3);
                });
    }

    @Test
    void theInvoiceIsRoundedToTheCurrencysMinorUnit() {
        dev.archetypes.money.Currency gbp = dev.archetypes.money.Currency.iso("GBP", "£", "p");
        dev.archetypes.money.Currency jpy = dev.archetypes.money.Currency.iso("JPY", "¥", null);
        dev.archetypes.money.Currency bhd = dev.archetypes.money.Currency.iso("BHD", "BD", "fils");
        assertThat(OrderEventsRunner.payable(new dev.archetypes.money.Money(new BigDecimal("8.9955"), gbp)).amount())
                .isEqualByComparingTo("9.00");
        assertThat(OrderEventsRunner.payable(new dev.archetypes.money.Money(new BigDecimal("1234.5"), jpy)).amount())
                .isEqualByComparingTo("1235");
        assertThat(OrderEventsRunner.payable(new dev.archetypes.money.Money(new BigDecimal("1.23456"), bhd)).amount())
                .isEqualByComparingTo("1.235");
    }
}
