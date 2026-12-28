package dev.archetypes.e2e;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Service slots (Phase 16b) in short steps through the API. Slot times are relative to now, since the capacity
 * manager weighs them against the moment asked; they are whole hours, so the JSON compares exactly.
 */
public class ServiceSteps {

    private final ApiSteps api;
    private final World world;

    public ServiceSteps(ApiSteps api, World world) {
        this.api = api;
        this.world = world;
    }

    @Given("Acme sells widget installation at 45.00")
    public void installation() throws Exception {
        api.post("/api/products", """
                {"id": "INSTALL-1", "name": "Widget installation", "description": "a two-hour visit to fit a widget",
                 "prices": [{"amount": "45.00", "currency": "GBP"}]}
                """);
        api.status(201);
    }

    @When("I remember the time {int} day(s) and {int} hour(s) from now as {string}")
    public void time(int days, int hours, String name) {
        world.remember(name, Instant.now().truncatedTo(ChronoUnit.HOURS)
                .plus(Duration.ofDays(days)).plus(Duration.ofHours(hours)).toString());
    }

    @When("Bob books {int} installation(s)")
    public void book(int number) throws Exception {
        api.post("/api/orders", """
                {"kind": "SALES", "salesChannel": "web",
                 "parties": {"VENDOR": "acme", "PAYMENT_RECEIVER": "acme", "ORDER_INITIATOR": "bob",
                             "PURCHASER": "bob"},
                 "orderReceiver": "bob",
                 "lines": [{"productType": "INSTALL-1", "quantity": %d, "taxes": [{"type": "VAT", "rate": "0"}]}]}
                """.formatted(number));
        api.status(201);
        api.remember("/id", "order");
        api.post("/api/orders/<order>/events", "{\"type\": \"OPEN\"}");
        api.status(200);
    }
}
