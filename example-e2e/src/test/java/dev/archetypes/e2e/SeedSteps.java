package dev.archetypes.e2e;

import dev.archetypes.example.spring.WidgetSaleRunner;
import dev.archetypes.order.OrderManager;
import dev.archetypes.order.PartySummaryRoleInOrder;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyManager;
import io.cucumber.java.en.Given;

/**
 * Data a scenario starts from that the API can't yet create. The widget sale is recorded through the app's own
 * runner, and the identifiers it picks are remembered as {@code <acme>}, {@code <bob>} and {@code <order>}.
 */
public class SeedSteps {

    private final WidgetSaleRunner widgetSale;
    private final PartyManager parties;
    private final OrderManager orders;
    private final World world;

    public SeedSteps(WidgetSaleRunner widgetSale, PartyManager parties, OrderManager orders, World world) {
        this.widgetSale = widgetSale;
        this.parties = parties;
        this.orders = orders;
        this.world = world;
    }

    @Given("the widget sale has been recorded")
    public void widgetSale() {
        widgetSale.run();
        Party acme = parties.findPartiesByName("Acme Ltd").getFirst();
        Party bob = parties.findPartiesByName("Bob Jones").getFirst();
        world.remember("acme", acme.id().identifier());
        world.remember("bob", bob.id().identifier());
        world.remember("order", orders.findOrders(bob.id(), PartySummaryRoleInOrder.PURCHASER).getFirst().id()
                .identifier());
    }
}
