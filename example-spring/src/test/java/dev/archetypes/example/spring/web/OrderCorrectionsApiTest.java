package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/** After-the-fact corrections to an order's trail (Phase 17): rejections, assessments and returns. */
class OrderCorrectionsApiTest extends OrderApiFixtures {

    MvcTestResult correct(JsonNode order, String kind, String json) {
        return post("/api/orders/" + order.get("id").stringValue() + "/" + kind, json);
    }

    JsonNode despatchedTwo(JsonNode order) throws Exception {
        return ok(order, """
                {"type": "DESPATCH", "despatchIdentifier": "D-9", "lines": [{"line": "1", "quantity": 2}]}""");
    }

    static String last(JsonNode view) {
        JsonNode history = view.get("history");
        return history.get(history.size() - 1).get("summary").stringValue();
    }

    static String at(JsonNode view, int index) {
        return view.get("history").get(index).get("summary").stringValue();
    }

    @Test
    void rejectingItemsOnADespatch() throws Exception {
        JsonNode order = opened(salesOrder());
        despatchedTwo(order);
        JsonNode corrected = status(correct(order, "rejections",
                "{\"event\": \"D-9\", \"line\": \"1\", \"count\": 2, \"reason\": \"dented\"}"), 200);
        assertThat(last(corrected)).isEqualTo("Despatched 2 items (D-9), 2 rejected");
    }

    @Test
    void rejectingMoreThanWereSentIsRefused() throws Exception {
        JsonNode order = opened(salesOrder());
        despatchedTwo(order);
        status(correct(order, "rejections", "{\"event\": \"D-9\", \"line\": \"1\", \"count\": 3}"), 400);
        status(correct(order, "rejections", "{\"event\": \"D-9\", \"line\": \"1\", \"count\": 0}"), 400);
        assertThat(last(get(order))).isEqualTo("Despatched 2 items (D-9)");
    }

    @Test
    void anUnknownDespatchIs404() throws Exception {
        JsonNode order = opened(salesOrder());
        despatchedTwo(order);
        status(correct(order, "rejections", "{\"event\": \"D-404\", \"line\": \"1\", \"count\": 1}"), 404);
        status(correct(order, "rejections", "{\"event\": \"D-9\", \"line\": \"7\", \"count\": 1}"), 404);
        status(post("/api/orders/nobody/rejections", "{\"event\": \"D-9\", \"line\": \"1\", \"count\": 1}"), 404);
    }

    @Test
    void aPartlyAssessedDeliverySaysHowManyLines() throws Exception {
        JsonNode order = opened(purchaseOrder());
        ok(order, """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 2,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gadget));
        JsonNode received = ok(order, "{\"type\": \"RECEIPT\"}");
        JsonNode receipt = received.get("history").get(2);
        String delivery = receipt.get("identifier").stringValue();
        assertThat(receipt.get("unassessed").valueStream().map(JsonNode::stringValue)).containsExactly("1", "2");
        JsonNode partly = status(correct(order, "assessments",
                "{\"event\": \"%s\", \"line\": \"1\"}".formatted(delivery)), 200);
        assertThat(at(partly, 2)).endsWith("), 1 of 2 lines assessed");
        assertThat(partly.get("history").get(2).get("unassessed").valueStream().map(JsonNode::stringValue))
                .containsExactly("2");
        JsonNode all = status(correct(order, "assessments",
                "{\"event\": \"%s\", \"line\": \"2\"}".formatted(delivery)), 200);
        assertThat(at(all, 2)).endsWith("), assessed");
        assertThat(all.get("history").get(2).get("unassessed")).isEmpty();
    }

    @Test
    void assessingADelivery() throws Exception {
        JsonNode order = opened(purchaseOrder());
        JsonNode received = ok(order, "{\"type\": \"RECEIPT\"}");
        String delivery = received.get("history").get(1).get("identifier").stringValue();
        JsonNode assessed = status(correct(order, "assessments",
                "{\"event\": \"%s\", \"line\": \"1\"}".formatted(delivery)), 200);
        assertThat(at(assessed, 1)).isEqualTo("Received 3 items (" + delivery + "), assessed");
        status(correct(order, "assessments", "{\"event\": \"nope\", \"line\": \"1\"}"), 404);
    }

    @Test
    void rejectingOnADeliveryToo() throws Exception {
        JsonNode order = opened(purchaseOrder());
        String delivery = ok(order, "{\"type\": \"RECEIPT\"}").get("history").get(1).get("identifier")
                .stringValue();
        JsonNode corrected = status(correct(order, "rejections",
                "{\"event\": \"%s\", \"line\": \"1\", \"count\": 1}".formatted(delivery)), 200);
        assertThat(at(corrected, 1)).isEqualTo("Received 3 items (" + delivery + "), 1 rejected");
    }

    @Test
    void returnsAfterACancellation() throws Exception {
        JsonNode order = opened(salesOrder());
        despatchedTwo(order);
        ok(order, "{\"type\": \"CANCEL\", \"reason\": \"changed my mind\"}");
        JsonNode returned = status(correct(order, "returns", """
                {"event": 2, "items": [{"line": "1", "reason": "unopened"}, {"line": "1"}]}"""), 200);
        assertThat(at(returned, 2)).isEqualTo("Cancelled: changed my mind, 2 items returned");
        assertThat(returned.get("history").get(2).get("lines").valueStream().map(JsonNode::stringValue))
                .containsExactly("1");
    }

    @Test
    void returnsAfterALineAmendment() throws Exception {
        JsonNode order = opened(salesOrder());
        despatchedTwo(order);
        ok(order, """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gadget));
        ok(order, "{\"type\": \"AMEND_LINE\", \"target\": \"1\"}");
        JsonNode returned = status(correct(order, "returns", "{\"event\": 3, \"items\": [{\"line\": \"1\"}]}"),
                200);
        assertThat(at(returned, 3)).isEqualTo("Line 1 removed, 1 item returned");
        assertThat(returned.get("history").get(3).get("lines").valueStream().map(JsonNode::stringValue))
                .containsExactly("1"); // removed, but still the line its returns name
        assertThat(returned.get("history").get(1).get("lines").valueStream().map(JsonNode::stringValue))
                .containsExactly("1");
        assertThat(returned.get("history").get(0).get("lines")).isEmpty();
    }

    @Test
    void returnsAgainstAnotherKindOfEventAre400() throws Exception {
        JsonNode order = opened(salesOrder());
        status(correct(order, "returns", "{\"event\": 0, \"items\": [{\"line\": \"1\"}]}"), 400);
    }

    @Test
    void aHistoryIndexOutOfRangeIs404() throws Exception {
        JsonNode order = opened(salesOrder());
        status(correct(order, "returns", "{\"event\": 5, \"items\": [{\"line\": \"1\"}]}"), 404);
        status(correct(order, "returns", "{\"event\": -1, \"items\": [{\"line\": \"1\"}]}"), 404);
    }

    @Test
    void returnsNeedAtLeastOneItem() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, "{\"type\": \"CANCEL\"}");
        status(correct(order, "returns", "{\"event\": 1, \"items\": []}"), 400);
        status(correct(order, "returns", "{\"event\": 1}"), 400);
        status(correct(order, "returns", "{\"items\": [{\"line\": \"1\"}]}"), 400);
    }
}
