package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Parties, products and orders for the Phase 17 order tests: Bob buys gizmos from Acme, Acme buys from a supplier. */
@SpringBootTest
@AutoConfigureMockMvc
abstract class OrderApiFixtures {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    final String suffix = UUID.randomUUID().toString().substring(0, 8);
    final String gizmo = "Z-" + suffix;
    final String gadget = "G-" + suffix;
    final String acme = "acme-" + suffix;
    final String bob = "bob-" + suffix;
    final String carol = "carol-" + suffix;
    final String supplier = "supplier-" + suffix;

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static JsonNode status(MvcTestResult result, int expected) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(expected);
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    void party(String id, String kind, String names) throws Exception {
        status(post("/api/parties", """
                {"id": "%s", "kind": "%s", %s, "addresses": [
                  {"kind": "GEOGRAPHIC", "lines": ["1 Mill Road"], "city": "Leeds", "country": "GB", "uses": ["work"]}]}
                """.formatted(id, kind, names)), 201);
    }

    void product(String id, String price) throws Exception {
        status(post("/api/products", """
                {"id": "%s", "name": "%s", "prices": [{"amount": "%s", "currency": "GBP"}]}
                """.formatted(id, id, price)), 201);
    }

    @BeforeEach
    void partiesAndProducts() throws Exception {
        party(acme, "ORGANIZATION", "\"name\": \"Acme " + suffix + "\"");
        party(supplier, "ORGANIZATION", "\"name\": \"Supplier " + suffix + "\"");
        party(bob, "PERSON", "\"givenName\": \"Bob\", \"familyName\": \"Jones " + suffix + "\"");
        party(carol, "PERSON", "\"givenName\": \"Carol\", \"familyName\": \"Smith " + suffix + "\"");
        product(gizmo, "10.00");
        product(gadget, "4.00");
    }

    /** Bob's sales order from Acme for 3 gizmos at 10.00, no tax: total 30. */
    JsonNode salesOrder() throws Exception {
        return status(post("/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s",
                 "PURCHASER": "%s"}, "orderReceiver": "%s",
                 "lines": [{"productType": "%s", "quantity": 3, "taxes": [{"type": "VAT", "rate": "0"}]}]}
                """.formatted(acme, acme, bob, bob, bob, gizmo)), 201);
    }

    /** Acme's purchase order from the supplier for 3 gizmos: total 30. */
    JsonNode purchaseOrder() throws Exception {
        return status(post("/api/orders", """
                {"kind": "PURCHASE", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s",
                 "PURCHASER": "%s"}, "orderReceiver": "%s",
                 "lines": [{"productType": "%s", "quantity": 3, "taxes": [{"type": "VAT", "rate": "0"}]}]}
                """.formatted(supplier, supplier, acme, acme, acme, gizmo)), 201);
    }

    MvcTestResult event(JsonNode order, String json) {
        return post("/api/orders/" + order.get("id").stringValue() + "/events", json);
    }

    JsonNode ok(JsonNode order, String json) throws Exception {
        return status(event(order, json), 200);
    }

    JsonNode opened(JsonNode order) throws Exception {
        return ok(order, "{\"type\": \"OPEN\"}");
    }

    JsonNode get(JsonNode order) throws Exception {
        return status(mvc.get().uri("/api/orders/" + order.get("id").stringValue()).exchange(), 200);
    }

    static String amount(JsonNode view, String field) {
        return view.get(field).get("amount").stringValue();
    }
}
