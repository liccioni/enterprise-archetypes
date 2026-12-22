package dev.archetypes.e2e;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;

/**
 * The demo's journey in short steps, every one through the API as a client would make it. The full sale leaves
 * Acme, Bob and the order remembered as {@code <acme>}, {@code <bob>} and {@code <order>}.
 */
public class WidgetSaleSteps {

    private final ApiSteps api;
    private final World world;

    public WidgetSaleSteps(ApiSteps api, World world) {
        this.api = api;
        this.world = world;
    }

    private void created(String path, String json) throws Exception {
        api.post(path, json);
        api.status(201);
    }

    private void event(String json) throws Exception {
        api.post("/api/orders/<order>/events", json);
        api.status(200);
    }

    @Given("the organization {string} with identifier {string}")
    public void organization(String name, String id) throws Exception {
        created("/api/parties", """
                {"id": "%s", "kind": "ORGANIZATION", "name": "%s", "description": "makes widgets",
                 "addresses": [
                   {"kind": "GEOGRAPHIC", "lines": ["1 Factory Lane"], "city": "Sheffield", "country": "GB",
                    "uses": ["head office"]},
                   {"kind": "EMAIL", "emailAddress": "hello@acme.example", "uses": ["sales"]}]}
                """.formatted(id, name));
        world.remember(id, id);
    }

    @Given("the person {string} with identifier {string}")
    public void person(String name, String id) throws Exception {
        String[] parts = name.split(" ", 2);
        created("/api/parties", """
                {"id": "%s", "kind": "PERSON", "givenName": "%s", "familyName": "%s", "gender": "MALE",
                 "addresses": [
                   {"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "city": "Manchester", "country": "GB",
                    "uses": ["home"]},
                   {"kind": "TELECOM", "countryCode": "44", "nationalDirectDialingPrefix": "0", "areaCode": "161",
                    "number": "4960123", "physicalType": "landline", "uses": ["home"]}]}
                """.formatted(id, parts[0], parts[1]));
        world.remember(id, id);
    }

    @Given("Acme lists the widget at 2.50, or 2.25 for 10 or more")
    public void widget() throws Exception {
        created("/api/products", """
                {"id": "WIDGET-1", "name": "Widget", "description": "a standard widget",
                 "prices": [
                   {"amount": "2.50", "currency": "GBP"},
                   {"amount": "2.25", "currency": "GBP",
                    "rule": {"name": "volume discount", "condition": "quantityOrdered >= 10"}}]}
                """);
    }

    @When("Bob orders {int} widgets")
    public void order(int quantity) throws Exception {
        api.post("/api/orders", """
                {"kind": "SALES", "salesChannel": "telephone",
                 "parties": {"VENDOR": "acme", "PAYMENT_RECEIVER": "acme", "ORDER_INITIATOR": "bob",
                             "PURCHASER": "bob"},
                 "orderReceiver": "bob",
                 "lines": [{"productType": "WIDGET-1", "quantity": %d, "taxes": [{"type": "VAT", "rate": "17.5"}]}]}
                """.formatted(quantity));
        api.status(201);
        api.remember("/id", "order");
    }

    @Given("Bob has ordered {int} widgets")
    public void ordered(int quantity) throws Exception {
        order(quantity);
    }

    /** The whole sale, as the terminal story and the app's startup runner tell it. */
    @Given("the widget sale has been recorded")
    public void widgetSale() throws Exception {
        organization("Acme Ltd", "acme");
        person("Bob Jones", "bob");
        widget();
        order(12);
        event("{\"type\": \"OPEN\"}");
        event("""
                {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 12}]}
                """);
        event("{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"31.73\", \"currency\": \"GBP\"}");
        event("{\"type\": \"CLOSE\"}");
    }
}
