package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Listing a product, drafting an order and moving it through its lifecycle over HTTP (Phase 9c). */
@SpringBootTest
@AutoConfigureMockMvc
class WidgetSaleApiTest {

    @Autowired
    MockMvcTester mvc;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String acme = "acme-" + suffix;
    private final String bob = "bob-" + suffix;
    private final String widget = "WIDGET-" + suffix;

    private MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private void parties() {
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "ORGANIZATION", "name": "Acme",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["1 Factory Lane"], "country": "GB", "uses": ["office"]},
                               {"kind": "EMAIL", "emailAddress": "hello@acme.example", "uses": ["sales"]}]}
                """.formatted(acme))).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/parties", """
                {"id": "%s", "kind": "PERSON", "givenName": "Bob", "familyName": "Jones",
                 "addresses": [{"kind": "GEOGRAPHIC", "lines": ["2 Mill Road"], "country": "GB", "uses": ["home"]},
                               {"kind": "TELECOM", "number": "4960123", "uses": ["home"]}]}
                """.formatted(bob))).hasStatus(HttpStatus.CREATED);
    }

    private void widget() {
        assertThat(post("/api/products", """
                {"id": "%s", "name": "Widget", "prices": [
                  {"amount": "2.50", "currency": "GBP", "validFrom": "2000-01-01T00:00:00Z"},
                  {"amount": "2.25", "currency": "GBP",
                   "rule": {"name": "volume", "condition": "quantityOrdered >= 10"}}]}
                """.formatted(widget))).hasStatus(HttpStatus.CREATED);
    }

    private String order(int quantity) throws Exception {
        MvcTestResult result = post("/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%1$s", "ORDER_INITIATOR": "%s",
                             "PURCHASER": "%2$s"}, "orderReceiver": "%2$s",
                 "lines": [{"productType": "%s", "quantity": %d, "taxes": [{"type": "VAT", "rate": "17.5"}]}]}
                """.formatted(acme, bob, widget, quantity));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private MvcTestResult event(String orderId, String json) {
        return post("/api/orders/" + orderId + "/events", json);
    }

    @Test
    void listsAProductOnce() {
        widget();

        assertThat(mvc.get().uri("/api/products/{id}", widget)).hasStatusOk()
                .bodyJson().extractingPath("$.prices[1].preconditions.name").isEqualTo("volume");
        assertThat(post("/api/products", """
                {"id": "%s", "name": "Again", "prices": [{"amount": "1", "currency": "GBP"}]}
                """.formatted(widget)))
                .hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.detail")
                .isEqualTo("product type %s is already listed".formatted(widget));
    }

    @Test
    void aProductNeedsAPrice() {
        assertThat(post("/api/products", "{\"id\": \"%s\", \"name\": \"Widget\"}".formatted(widget)))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("product type %s needs at least one price".formatted(widget));
    }

    @Test
    void badProductsAreBadRequests() {
        for (String price : new String[] {
                "{\"amount\": \"1\", \"currency\": \"XXX\"}",
                "{\"amount\": \"1\"}",
                "{\"currency\": \"GBP\"}",
                "{\"amount\": \"1\", \"currency\": \"GBP\", \"rule\": {\"condition\": \"quantityOrdered >= 1\"}}",
                "{\"amount\": \"1\", \"currency\": \"GBP\", \"rule\": {\"name\": \"r\"}}",
                "{\"amount\": \"1\", \"currency\": \"GBP\", \"rule\": {\"name\": \"r\", \"condition\": \">=\"}}"}) {
            assertThat(post("/api/products", "{\"id\": \"%s\", \"name\": \"W\", \"prices\": [%s]}"
                    .formatted(widget, price))).as(price).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(post("/api/products", "{\"name\": \"W\"}")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("id is required");
    }

    @Test
    void theWholeSale() throws Exception {
        parties();
        widget();
        String orderId = order(12);

        assertThat(mvc.get().uri("/api/orders/{id}", orderId)).hasStatusOk().bodyJson()
                .extractingPath("$.lines[0].unitPrice.amount").isEqualTo("2.25");
        assertThat(event(orderId, "{\"type\": \"OPEN\"}")).hasStatusOk();
        assertThat(event(orderId, """
                {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 12}]}
                """)).hasStatusOk();
        assertThat(event(orderId, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"31.73\", \"currency\": \"GBP\"}"))
                .hasStatusOk();
        assertThat(event(orderId, "{\"type\": \"CLOSE\"}")).hasStatusOk().bodyJson()
                .extractingPath("$.status").isEqualTo("CLOSED");
    }

    @Test
    void anOrderIsCancelled() throws Exception {
        parties();
        widget();
        String orderId = order(3);

        assertThat(mvc.get().uri("/api/orders/{id}", orderId)).bodyJson()
                .extractingPath("$.lines[0].unitPrice.amount").isEqualTo("2.5");
        assertThat(event(orderId, "{\"type\": \"OPEN\"}")).hasStatusOk();
        assertThat(event(orderId, "{\"type\": \"CANCEL\", \"reason\": \"changed mind\"}")).hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("CANCELLED");
    }

    @Test
    void aPurchaseOrderWithNothingInItIsDrafted() {
        assertThat(post("/api/orders", "{\"kind\": \"PURCHASE\"}")).hasStatus(HttpStatus.CREATED)
                .bodyJson().extractingPath("$.status").isEqualTo("INITIALIZING");
    }

    @Test
    void aLineNeedsATax() {
        widget();
        assertThat(post("/api/orders", """
                {"kind": "SALES", "lines": [{"productType": "%s", "quantity": 1}]}
                """.formatted(widget))).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
                .isEqualTo("§9.9 an order line carries at least one tax, even a zero one");
    }

    @Test
    void badOrdersAreBadRequests() {
        parties();
        widget();
        assertThat(post("/api/products", """
                {"id": "%s-BULK", "name": "Bulk only", "prices": [{"amount": "1", "currency": "GBP",
                 "rule": {"name": "bulk", "condition": "quantityOrdered >= 100"}}]}
                """.formatted(widget))).hasStatus(HttpStatus.CREATED);
        String nameless = "nameless-" + suffix;
        assertThat(post("/api/parties", "{\"id\": \"%s\", \"kind\": \"ORGANIZATION\", \"name\": \"No address\"}"
                .formatted(nameless))).hasStatus(HttpStatus.CREATED);
        String[][] cases = {
                {"{\"kind\": \"BARTER\"}", "kind must be SALES or PURCHASE: BARTER"},
                {"{}", "kind must be SALES or PURCHASE: null"},
                {"{\"kind\": \"SALES\", \"parties\": {\"VENDOR\": \"nobody\"}}", "no party nobody"},
                {"{\"kind\": \"SALES\", \"parties\": {\"VENDOR\": \"%s\"}}".formatted(nameless),
                        "party %s has no postal address".formatted(nameless)},
                {"{\"kind\": \"SALES\", \"orderReceiver\": \"nobody\"}", "no party nobody"},
                {"{\"kind\": \"SALES\", \"lines\": [{\"quantity\": 1}]}", "productType is required"},
                {"{\"kind\": \"SALES\", \"lines\": [{\"productType\": \"GADGET\", \"quantity\": 1}]}",
                        "no product type GADGET"},
                {"{\"kind\": \"SALES\", \"lines\": [{\"productType\": \"%s\", \"quantity\": 0}]}".formatted(widget),
                        "quantity must be at least 1: 0"},
                {"{\"kind\": \"SALES\", \"lines\": [{\"productType\": \"%s-BULK\", \"quantity\": 5}]}"
                        .formatted(widget), "no price of %s-BULK applies to 5".formatted(widget)}};
        for (String[] c : cases) {
            assertThat(post("/api/orders", c[0])).as(c[0]).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.detail").isEqualTo(c[1]);
        }
        assertThat(post("/api/orders", "{\"kind\": \"SALES\", \"parties\": {\"KING\": \"%s\"}}".formatted(acme)))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void badEventsAreRefused() throws Exception {
        parties();
        widget();
        String orderId = order(12);
        String[][] badRequests = {
                {"{}", "type must be one of OPEN, DESPATCH, ACCEPT_PAYMENT, RECEIPT, CLOSE or CANCEL: null"},
                {"{\"type\": \"REFUND\"}", "type must be one of OPEN, DESPATCH, ACCEPT_PAYMENT, RECEIPT, CLOSE or CANCEL: REFUND"},
                {"{\"type\": \"DESPATCH\", \"despatchIdentifier\": \"D-1\"}", "§9.18 a despatch has at least one line"},
                {"{\"type\": \"DESPATCH\", \"despatchIdentifier\": \"D-1\", \"lines\": [{\"quantity\": 1}]}",
                        "line is required"},
                {"{\"type\": \"ACCEPT_PAYMENT\", \"currency\": \"GBP\"}", "amount is required"},
                {"{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"1\"}", "currency is required"},
                {"{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"1\", \"currency\": \"XXX\"}", "no currency XXX"}};
        for (String[] c : badRequests) {
            assertThat(event(orderId, c[0])).as(c[0]).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.detail").isEqualTo(c[1]);
        }
        assertThat(event(orderId, "{\"type\": \"CLOSE\"}")).hasStatus(HttpStatus.CONFLICT);
        assertThat(event("no-such-order", "{\"type\": \"OPEN\"}")).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("no order no-such-order");
    }
}
