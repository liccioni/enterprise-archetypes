package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.Order;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.order.PartySummaryRoleInOrder;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * With the demo on, widget installation is a service sold in slots (Phase 16b): two a weekday for four weeks, those
 * starting within 14 days on sale, and one booked by Bob's order. Its own context, as in {@link InventoryRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=service-runner-test"})
@AutoConfigureMockMvc
class ServiceRunnerTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OrderManager orders;

    @Test
    void installationIsAServiceWithSlotsOnSaleAndHeldBack() {
        assertThat(mvc.get().uri("/api/products/INSTALL-1/stock")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.kind").isEqualTo("SERVICE");
            assertThat(json).extractingPath("$.reserved").isEqualTo(1);
            assertThat(json).extractingPath("$.available").asNumber().isNotEqualTo(0);
            assertThat(json).extractingPath("$.heldBack").asNumber().isNotEqualTo(0);
        });
    }

    @Test
    void schedulesTwoSlotsEachWeekdayForFourWeeks() {
        String to = Instant.now().plus(Duration.ofDays(40)).toString();
        assertThat(mvc.get().uri("/api/products/INSTALL-1/slots?to=" + to)).hasStatusOk().bodyJson()
                .extractingPath("$").asArray().hasSize(40);
    }

    @Test
    void bobHasBookedTheFirstSlot() {
        Order booking = orders.findOrders(ValidityPeriod.ALWAYS).stream()
                .filter(order -> order.lines().stream()
                        .anyMatch(line -> line.productType().identifier().equals("INSTALL-1")))
                .findFirst().orElseThrow();
        assertThat(booking.status()).isEqualTo(OrderStatus.OPEN);
        assertThat(booking.parties().get(PartySummaryRoleInOrder.PURCHASER).name()).isEqualTo("Bob Jones");
        assertThat(mvc.get().uri("/api/orders/" + booking.id().identifier())).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.stock[0].state").isEqualTo("RESERVED");
                    assertThat(json).extractingPath("$.stock[0].slots").asArray().hasSize(1);
                });
    }

    @Test
    void theCatalogListsInstallation() {
        assertThat(mvc.get().uri("/api/products/INSTALL-1")).hasStatusOk().bodyJson()
                .extractingPath("$.name").isEqualTo("Widget installation");
    }
}
