package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.kitchen.KitchenRunner;
import dev.archetypes.party.PartyManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Both demos on, as under {@code bootRun} and in the container: the shop's and the kitchen's data are seeded side by
 * side in one store. Its own context, as in {@link InventoryRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", KitchenRunner.ENABLED + "=true",
    "spring.application.name=kitchen-demo-test"})
@AutoConfigureMockMvc
class KitchenDemoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PartyManager parties;

    @Test
    void theOverviewListsTheKitchenDemosTwoSites() {
        assertThat(mvc.get().uri("/api/kitchen/overview")).hasStatusOk().bodyJson()
                .extractingPath("$.sites[*].name").asArray().containsExactly("Central Kitchen", "Harbour Café");
    }

    @Test
    void theShopsPartiesAreThereToo() {
        assertThat(parties.findPartiesByName("Acme Ltd")).hasSize(1);
        assertThat(parties.findPartiesByName("Harbour Kitchens Ltd")).hasSize(1);
    }
}
