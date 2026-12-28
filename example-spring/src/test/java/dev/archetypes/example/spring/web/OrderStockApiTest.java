package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Orders reserve, deliver, release and receive stock (Phase 16, §8.5, §8.9). Every test runs once per wiring
 * ({@link DirectWiringOrderStockApiTest}, {@link EventsWiringOrderStockApiTest}): the behaviour must not depend on it.
 */
@AutoConfigureMockMvc
@RecordApplicationEvents
abstract class OrderStockApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ApplicationEvents events;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String widget = "W-" + suffix;
    private final String gadget = "G-" + suffix;
    private final String acme = "acme-" + suffix;
    private final String bob = "bob-" + suffix;
    private final String supplier = "supplier-" + suffix;

    String widget() {
        return widget;
    }

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static void created(MvcTestResult result) {
        try {
            assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(201);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    static JsonNode json(MvcTestResult result) throws Exception {
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    JsonNode get(String path) throws Exception {
        MvcTestResult result = mvc.get().uri(path).exchange();
        assertThat(result).hasStatusOk();
        return json(result);
    }

    JsonNode stock(String product) throws Exception {
        return get("/api/products/" + product + "/stock");
    }

    MvcTestResult event(String order, String json) {
        return post("/api/orders/" + order + "/events", json);
    }

    JsonNode ok(MvcTestResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return json(result);
    }

    @BeforeEach
    void stockAndParties() {
        for (String product : new String[] {widget, gadget}) {
            assertThat(post("/api/products", """
                    {"id": "%s", "name": "%s", "prices": [{"amount": "2.00", "currency": "GBP"}]}
                    """.formatted(product, product))).satisfies(OrderStockApiTest::created);
        }
        assertThat(mvc.put().uri("/api/products/" + widget + "/inventory").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cancellation": {"name": "unpaid", "condition": "NOT paid"},
                         "restock": {"name": "low", "condition": "cover < reorderLevel"},
                         "restockContext": {"reorderLevel": 25}}""").exchange()).satisfies(OrderStockApiTest::created);
        assertThat(post("/api/products/" + widget + "/stock", "{\"count\": 20}")).hasStatusOk();
        party(acme, "ORGANIZATION", "\"name\": \"Acme " + suffix + "\"");
        party(supplier, "ORGANIZATION", "\"name\": \"Supplier " + suffix + "\"");
        party(bob, "PERSON", "\"givenName\": \"Bob\", \"familyName\": \"Jones " + suffix + "\"");
    }

    private void party(String id, String kind, String names) {
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "%s", %s, "addresses": [
                  {"kind": "GEOGRAPHIC", "lines": ["1 Mill Road"], "city": "Leeds", "country": "GB", "uses": ["work"]}]}
                """.formatted(id, kind, names))).satisfies(OrderStockApiTest::created);
    }

    /** A sales order from Bob with one line per (product, quantity) pair; returns the order's JSON. */
    JsonNode salesOrder(Object... productsAndQuantities) throws Exception {
        return order("SALES", """
                "VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s", "PURCHASER": "%s"
                """.formatted(acme, acme, bob, bob), bob, productsAndQuantities);
    }

    JsonNode purchaseOrder(Object... productsAndQuantities) throws Exception {
        return order("PURCHASE", """
                "VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "PURCHASER": "%s", "ORDER_INITIATOR": "%s"
                """.formatted(supplier, supplier, acme, acme), acme, productsAndQuantities);
    }

    private JsonNode order(String kind, String parties, String receiver, Object... productsAndQuantities)
            throws Exception {
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < productsAndQuantities.length; i += 2) {
            if (i > 0) {
                lines.append(", ");
            }
            lines.append("{\"productType\": \"%s\", \"quantity\": %d, \"taxes\": [{\"type\": \"VAT\", \"rate\": \"0\"}]}"
                    .formatted(productsAndQuantities[i], productsAndQuantities[i + 1]));
        }
        MvcTestResult result = post("/api/orders", """
                {"kind": "%s", "parties": {%s}, "orderReceiver": "%s", "lines": [%s]}
                """.formatted(kind, parties, receiver, lines));
        assertThat(result).satisfies(OrderStockApiTest::created);
        return json(result);
    }

    static String id(JsonNode order) {
        return order.get("id").stringValue();
    }

    static String line(JsonNode order, int index) {
        return order.get("lines").get(index).get("id").stringValue();
    }

    JsonNode open(JsonNode order) throws Exception {
        return ok(event(id(order), "{\"type\": \"OPEN\"}"));
    }

    MvcTestResult despatch(JsonNode order, String... linesAndQuantities) {
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < linesAndQuantities.length; i += 2) {
            if (i > 0) {
                lines.append(", ");
            }
            lines.append("{\"line\": \"%s\", \"quantity\": %s}".formatted(linesAndQuantities[i], linesAndQuantities[i + 1]));
        }
        return event(id(order), """
                {"type": "DESPATCH", "despatchIdentifier": "d-%s", "lines": [%s]}
                """.formatted(UUID.randomUUID(), lines));
    }

    @Test
    void openingASalesOrderReservesItsStock() throws Exception {
        JsonNode opened = open(salesOrder(widget, 6));
        JsonNode reserved = opened.get("stock").get(0);
        assertThat(reserved.get("product").stringValue()).isEqualTo(widget);
        assertThat(reserved.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(reserved.get("serials")).hasSize(6);
        JsonNode stock = stock(widget);
        assertThat(stock.get("available").intValue()).isEqualTo(14);
        assertThat(stock.get("reserved").intValue()).isEqualTo(6);
        assertThat(stock.get("needsRestock").booleanValue()).isTrue();
    }

    @Test
    void twoLinesOfOneProductMakeOneReservation() throws Exception {
        JsonNode opened = open(salesOrder(widget, 4, widget, 2));
        assertThat(opened.get("stock")).hasSize(1);
        assertThat(opened.get("stock").get(0).get("serials")).hasSize(6);
    }

    @Test
    void anUntrackedLineIsIgnoredAndMayBeDespatchedInParts() throws Exception {
        JsonNode order = salesOrder(widget, 2, gadget, 5);
        JsonNode opened = open(order);
        assertThat(opened.get("stock")).hasSize(1);
        assertThat(despatch(order, line(order, 1), "2")).hasStatusOk();
        assertThat(despatch(order, line(order, 1), "3")).hasStatusOk();
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(2);
    }

    @Test
    void anOrderWaitsWhenStockIsShortAndCantBeDespatched() throws Exception {
        JsonNode order = salesOrder(widget, 25);
        JsonNode waiting = open(order).get("stock").get(0);
        assertThat(waiting.get("state").stringValue()).isEqualTo("WAITING");
        assertThat(waiting.get("waitingPosition").intValue()).isEqualTo(1);
        assertThat(stock(widget).get("waitingList").get(0).get("number").intValue()).isEqualTo(25);
        assertThat(despatch(order, line(order, 0), "25")).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPathSatisfying("$.detail", d -> d.assertThat().asString().contains("waiting for stock"));
        JsonNode after = get("/api/orders/" + id(order));
        assertThat(after.get("status").stringValue()).isEqualTo("OPEN");
        assertThat(after.get("lines").get(0).get("numberOutstanding").intValue()).isEqualTo(25);
    }

    @Test
    void despatchingDeliversTheReservation() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        JsonNode despatched = ok(despatch(order, line(order, 0), "6"));
        assertThat(despatched.get("stock").get(0).get("state").stringValue()).isEqualTo("FULFILLED");
        JsonNode stock = stock(widget);
        assertThat(stock.get("available").intValue()).isEqualTo(14);
        assertThat(stock.get("reserved").intValue()).isZero();
        assertThat(stock.get("instances")).hasSize(14);
    }

    @Test
    void aPartialDespatchOfAStockedLineIsRefused() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        assertThat(despatch(order, line(order, 0), "4")).hasStatus(HttpStatus.CONFLICT);
        assertThat(get("/api/orders/" + id(order)).get("lines").get(0).get("numberOutstanding").intValue()).isEqualTo(6);
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(6);
    }

    @Test
    void cancellingBeforePaymentReleasesTheStockAndAfterPaymentIsRefused() throws Exception {
        JsonNode unpaid = salesOrder(widget, 6);
        open(unpaid);
        JsonNode cancelled = ok(event(id(unpaid), "{\"type\": \"CANCEL\", \"reason\": \"changed mind\"}"));
        assertThat(cancelled.get("stock").get(0).get("state").stringValue()).isEqualTo("CANCELLED");
        assertThat(stock(widget).get("available").intValue()).isEqualTo(20);

        JsonNode paid = salesOrder(widget, 6);
        open(paid);
        ok(event(id(paid), "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"12.00\", \"currency\": \"GBP\"}"));
        assertThat(event(id(paid), "{\"type\": \"CANCEL\", \"reason\": \"too late\"}"))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(get("/api/orders/" + id(paid)).get("status").stringValue()).isEqualTo("OPEN");
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(6);
    }

    @Test
    void cancellingAWaitingOrderWithdrawsItFromTheWaitingList() throws Exception {
        JsonNode order = salesOrder(widget, 25);
        open(order);
        ok(event(id(order), "{\"type\": \"CANCEL\", \"reason\": \"too slow\"}"));
        assertThat(stock(widget).get("waitingList")).isEmpty();
    }

    @Test
    void closingAnOrderThatStillHoldsStockIsRefused() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        assertThat(event(id(order), "{\"type\": \"CLOSE\"}")).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPathSatisfying("$.detail",
                        d -> d.assertThat().asString().contains("despatch or cancel it first"));
        JsonNode after = get("/api/orders/" + id(order));
        assertThat(after.get("status").stringValue()).isEqualTo("OPEN");
        assertThat(after.get("stock").get(0).get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(6);
    }

    @Test
    void productsWhoseIdsDifferOnlyByPunctuationGetTheirOwnReservations() throws Exception {
        String dotted = "W." + suffix;
        assertThat(post("/api/products", """
                {"id": "%s", "name": "%s", "prices": [{"amount": "2.00", "currency": "GBP"}]}
                """.formatted(dotted, dotted))).satisfies(OrderStockApiTest::created);
        assertThat(mvc.put().uri("/api/products/" + dotted + "/inventory").contentType(MediaType.APPLICATION_JSON)
                .content("{}").exchange()).satisfies(OrderStockApiTest::created);
        assertThat(post("/api/products/" + dotted + "/stock", "{\"count\": 5}")).hasStatusOk();
        JsonNode opened = open(salesOrder(widget, 2, dotted, 3));
        assertThat(opened.get("stock")).hasSize(2);
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(2);
        assertThat(stock(dotted).get("reserved").intValue()).isEqualTo(3);
    }

    @Test
    void amendingATrackedLineWhileItsStockIsHeldIsRefused() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        assertThat(event(id(order), """
                {"type": "AMEND_LINE", "target": "%s",
                 "newLine": {"productType": "%s", "quantity": 8, "taxes": [{"type": "VAT", "rate": "0"}]}}
                """.formatted(line(order, 0), widget))).hasStatus(HttpStatus.CONFLICT).bodyJson()
                .hasPathSatisfying("$.detail", d -> d.assertThat().asString().contains("release its stock first"));
        JsonNode after = get("/api/orders/" + id(order));
        assertThat(after.get("lines").get(0).get("numberOrdered").intValue()).isEqualTo(6);
        assertThat(stock(widget).get("reserved").intValue()).isEqualTo(6);
        assertThat(event(id(order), """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(widget))).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void amendingAnUntrackedLineOrAfterDeliveryIsFine() throws Exception {
        JsonNode order = salesOrder(widget, 6, gadget, 1);
        open(order);
        ok(event(id(order), """
                {"type": "AMEND_LINE", "target": "%s",
                 "newLine": {"productType": "%s", "quantity": 3, "taxes": [{"type": "VAT", "rate": "0"}]}}
                """.formatted(line(order, 1), gadget)));
        ok(despatch(order, line(order, 0), "6"));
        ok(event(id(order), "{\"type\": \"AMEND_LINE\", \"target\": \"%s\"}".formatted(line(order, 0))));
    }

    @Test
    void raisingOrAddingATrackedLineOnAnOpenOrderIsRefusedEvenWhenNothingIsHeld() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        ok(despatch(order, line(order, 0), "6"));
        assertThat(event(id(order), """
                {"type": "AMEND_LINE", "target": "%s",
                 "newLine": {"productType": "%s", "quantity": 8, "taxes": [{"type": "VAT", "rate": "0"}]}}
                """.formatted(line(order, 0), widget))).hasStatus(HttpStatus.CONFLICT);
        assertThat(event(id(order), """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(widget))).hasStatus(HttpStatus.CONFLICT);
        assertThat(get("/api/orders/" + id(order)).get("lines")).hasSize(1);
    }

    @Test
    void rejectingTrackedItemsOnAPurchaseDeliveryIsRefused() throws Exception {
        JsonNode purchase = purchaseOrder(widget, 10);
        open(purchase);
        JsonNode received = ok(event(id(purchase), "{\"type\": \"RECEIPT\"}"));
        String delivery = received.get("history").get(1).get("identifier").stringValue();
        int instances = stock(widget).get("instances").size();
        assertThat(post("/api/orders/" + id(purchase) + "/rejections", """
                {"event": "%s", "line": "%s", "count": 2}""".formatted(delivery, line(purchase, 0))))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(stock(widget).get("instances")).hasSize(instances);
        assertThat(get("/api/orders/" + id(purchase)).get("history").get(1).get("summary").stringValue())
                .doesNotContain("rejected");
    }

    @Test
    void closingAFulfilledOrderIsFine() throws Exception {
        JsonNode order = salesOrder(widget, 6);
        open(order);
        ok(despatch(order, line(order, 0), "6"));
        assertThat(event(id(order), "{\"type\": \"CLOSE\"}")).hasStatusOk();
    }

    @Test
    void receivingAPurchaseOrderAddsStockAndServesTheWaitingList() throws Exception {
        JsonNode waiting = salesOrder(widget, 25);
        open(waiting);
        JsonNode purchase = purchaseOrder(widget, 10, gadget, 3);
        open(purchase);
        assertThat(stock(widget).get("onOrder").intValue()).isEqualTo(10);
        assertThat(ok(event(id(purchase), "{\"type\": \"RECEIPT\"}")).get("stock")).isEmpty();
        JsonNode stock = stock(widget);
        assertThat(stock.get("onOrder").intValue()).isZero();
        assertThat(stock.get("instances")).hasSize(30);
        assertThat(stock.get("instances").get(29).get("serial").stringValue()).isEqualTo(widget + "-0030");
        JsonNode served = get("/api/orders/" + id(waiting)).get("stock").get(0);
        assertThat(served.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(served.get("serials")).hasSize(25);
    }

    @Test
    void aTrackedLineAddedByAmendmentIsOnOrder() throws Exception {
        int before = stock(widget).get("onOrder").intValue();
        JsonNode purchase = purchaseOrder(gadget, 2);
        open(purchase);
        ok(event(id(purchase), """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 5, "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(widget)));
        assertThat(stock(widget).get("onOrder").intValue()).isEqualTo(before + 5);
        ok(event(id(purchase), """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 3, "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(widget)));
        assertThat(stock(widget).get("onOrder").intValue()).isEqualTo(before + 8);
    }

    @Test
    void receiptIsOnlyForPurchaseOrders() throws Exception {
        JsonNode order = salesOrder(widget, 1);
        open(order);
        assertThat(event(id(order), "{\"type\": \"RECEIPT\"}")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void ordersForUntrackedProductsBehaveAsBefore() throws Exception {
        JsonNode order = salesOrder(gadget, 3);
        JsonNode opened = open(order);
        assertThat(opened.get("stock")).isEmpty();
        assertThat(despatch(order, line(order, 0), "3")).hasStatusOk();
        assertThat(event(id(order), "{\"type\": \"CLOSE\"}")).hasStatusOk();
        JsonNode purchase = purchaseOrder(gadget, 2);
        open(purchase);
        assertThat(ok(event(id(purchase), "{\"type\": \"RECEIPT\"}")).get("status").stringValue()).isEqualTo("OPEN");
    }

    @Test
    void despatchingTrackedAndUntrackedLinesTogetherDeliversTheReservation() throws Exception {
        JsonNode order = salesOrder(widget, 2, gadget, 3);
        open(order);
        assertThat(ok(despatch(order, line(order, 0), "2", line(order, 1), "3")).get("stock").get(0).get("state")
                .stringValue()).isEqualTo("FULFILLED");
    }

    @Test
    void cancellingAfterTheStockWasDespatchedLeavesItDelivered() throws Exception {
        JsonNode order = salesOrder(widget, 2, gadget, 3);
        open(order);
        ok(despatch(order, line(order, 0), "2"));
        JsonNode cancelled = ok(event(id(order), "{\"type\": \"CANCEL\", \"reason\": \"rest not needed\"}"));
        assertThat(cancelled.get("stock").get(0).get("state").stringValue()).isEqualTo("FULFILLED");
        assertThat(stock(widget).get("instances")).hasSize(18);
    }

    @Test
    void aPurchaseOrderCanOnlyBeReceivedOnce() throws Exception {
        JsonNode purchase = purchaseOrder(widget, 10);
        open(purchase);
        ok(event(id(purchase), "{\"type\": \"RECEIPT\"}"));
        assertThat(event(id(purchase), "{\"type\": \"RECEIPT\"}")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().hasPathSatisfying("$.detail", d -> d.assertThat().asString().contains("nothing outstanding"));
    }

    @Test
    void anOrderOpenedBeforeItsProductWasTrackedLeavesTheStockAlone() throws Exception {
        JsonNode order = salesOrder(gadget, 3);
        open(order);
        assertThat(mvc.put().uri("/api/products/" + gadget + "/inventory").contentType(MediaType.APPLICATION_JSON)
                .content("{}").exchange()).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/products/" + gadget + "/stock", "{\"count\": 5}")).hasStatusOk();
        assertThat(ok(despatch(order, line(order, 0), "1")).get("stock")).isEmpty();
        assertThat(ok(event(id(order), "{\"type\": \"CANCEL\", \"reason\": \"rest not needed\"}")).get("stock"))
                .isEmpty();
        assertThat(stock(gadget).get("available").intValue()).isEqualTo(5);
    }

    @Test
    void newStockNeverReusesTheSerialNumbersOfDeliveredStock() throws Exception {
        JsonNode order = salesOrder(widget, 20);
        open(order);
        ok(despatch(order, line(order, 0), "20"));
        assertThat(stock(widget).get("instances")).isEmpty();
        assertThat(post("/api/products/" + widget + "/stock", "{\"count\": 1}")).hasStatusOk();
        assertThat(stock(widget).get("instances").get(0).get("serial").stringValue()).isEqualTo(widget + "-0021");
    }
}
