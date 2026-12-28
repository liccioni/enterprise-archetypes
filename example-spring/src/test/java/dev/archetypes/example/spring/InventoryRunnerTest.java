package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.order.OrderKind;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.OrderStatus;
import dev.archetypes.party.PartyManager;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * With the demo on, Widgets are stock-tracked: twenty in stock and ten on an open purchase order from Northern
 * Widget Works (Phase 16). The extra property gives this test its own context, as in {@link EmploymentRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=inventory-runner-test"})
@AutoConfigureMockMvc
class InventoryRunnerTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OrderManager orders;

    @Autowired
    PartyManager parties;

    @Test
    void widgetsAreInStockAndOnOrder() {
        String[] serials = IntStream.rangeClosed(1, 20).mapToObj("WIDGET-1-%04d"::formatted).toArray(String[]::new);
        assertThat(mvc.get().uri("/api/products/WIDGET-1/stock")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.tracked").isEqualTo(true);
            // 20 after the sale, less the 3 that Bob's showcase order holds (Phase 17)
            assertThat(json).extractingPath("$.available").isEqualTo(17);
            assertThat(json).extractingPath("$.onOrder").isEqualTo(10);
            assertThat(json).extractingPath("$.reorderLevel").isEqualTo(25);
            assertThat(json).extractingPath("$.needsRestock").isEqualTo(false);
            assertThat(json).extractingPath("$.instances[*].serial").asArray().containsExactly((Object[]) serials);
        });
    }

    @Test
    void thePurchaseOrderIsOpenFromTheSupplier() {
        String supplier = parties.findPartiesByName("Northern Widget Works").getFirst().id().identifier();
        assertThat(orders.findOrders(ValidityPeriod.ALWAYS)).filteredOn(order -> order.kind() == OrderKind.PURCHASE).singleElement()
                .satisfies(order -> {
                    assertThat(order.status()).isEqualTo(OrderStatus.OPEN);
                    assertThat(order.lines()).singleElement().satisfies(line -> {
                        assertThat(line.productType().identifier()).isEqualTo("WIDGET-1");
                        assertThat(line.numberOrdered()).isEqualTo(10);
                    });
                    assertThat(order.parties().values()).anyMatch(p -> p.identifier().identifier().equals(supplier));
                });
    }

    @Test
    void bobsEarlierSaleTookNoStock() {
        String bobsOrder = orders.findOrders(ValidityPeriod.ALWAYS).stream().filter(order -> order.kind() == OrderKind.SALES)
                .findFirst().orElseThrow().id().identifier();
        assertThat(mvc.get().uri("/api/orders/" + bobsOrder)).hasStatusOk().bodyJson()
                .extractingPath("$.stock").asArray().isEmpty();
    }
}
