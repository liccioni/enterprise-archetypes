package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Service inventory through the API (Phase 16b, §8.6–8.7): tracking a service with a capacity manager, scheduling and
 * running slots, and orders booking them. Every test runs once per wiring ({@link DirectWiringServiceStockApiTest},
 * {@link EventsWiringServiceStockApiTest}).
 */
@AutoConfigureMockMvc
abstract class ServiceStockApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    @Autowired
    dev.archetypes.example.spring.inventory.OrderStock orderStock;

    @Autowired
    dev.archetypes.example.spring.inventory.WaitingListServer waitingListServer;

    final String suffix = UUID.randomUUID().toString().substring(0, 8);
    final String install = "I-" + suffix;
    final String widget = "W-" + suffix;
    final String acme = "acme-" + suffix;
    final String bob = "bob-" + suffix;

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    MvcTestResult put(String path, String json) {
        return mvc.put().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static JsonNode json(MvcTestResult result) throws Exception {
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    static JsonNode status(MvcTestResult result, int expected) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(expected);
        return json(result);
    }

    JsonNode get(String path) throws Exception {
        return status(mvc.get().uri(path).exchange(), 200);
    }

    JsonNode stock(String product) throws Exception {
        return get("/api/products/" + product + "/stock");
    }

    void product(String id) throws Exception {
        status(post("/api/products", """
                {"id": "%s", "name": "%s", "prices": [{"amount": "45.00", "currency": "GBP"}]}
                """.formatted(id, id)), 201);
    }

    MvcTestResult trackService(String product, String body) {
        return put("/api/products/" + product + "/service-inventory", body);
    }

    void party(String id, String kind, String names) throws Exception {
        status(post("/api/parties", """
                {"id": "%s", "kind": "%s", %s, "addresses": [
                  {"kind": "GEOGRAPHIC", "lines": ["1 Mill Road"], "city": "Leeds", "country": "GB", "uses": ["work"]}]}
                """.formatted(id, kind, names)), 201);
    }

    /** A whole hour {@code days} from now, so slot times compare exactly. */
    static Instant inDays(double days) {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofMinutes((long) (days * 24 * 60)));
    }

    void tracked() throws Exception {
        status(trackService(install, """
                {"capacityManager": "twoWeeksAhead", "cancellation": {"name": "unpaid", "condition": "NOT paid"}}"""),
                201);
    }

    MvcTestResult addSlots(String product, String body) {
        return post("/api/products/" + product + "/slots", body);
    }

    JsonNode slot(Instant start) throws Exception {
        return status(addSlots(install, "{\"start\": \"%s\", \"minutes\": 120, \"count\": 1}".formatted(start)), 200)
                .get(0);
    }

    JsonNode slots() throws Exception {
        return get("/api/products/" + install + "/slots");
    }

    JsonNode slotNamed(String serial) throws Exception {
        return slots().valueStream().filter(s -> s.get("serial").stringValue().equals(serial)).findFirst()
                .orElseThrow();
    }

    MvcTestResult slotEvent(String serial, String body) {
        return post("/api/products/" + install + "/slots/" + serial + "/events", body);
    }

    /** Bob's sales order from Acme for {@code number} of {@code product}; returns the order's JSON. */
    JsonNode salesOrder(String product, int number) throws Exception {
        return status(post("/api/orders", """
                {"kind": "SALES", "parties": {"VENDOR": "%s", "PAYMENT_RECEIVER": "%s", "ORDER_INITIATOR": "%s",
                 "PURCHASER": "%s"}, "orderReceiver": "%s", "lines": [{"productType": "%s", "quantity": %d,
                 "taxes": [{"type": "VAT", "rate": "0"}]}]}""".formatted(acme, acme, bob, bob, bob, product, number)),
                201);
    }

    MvcTestResult event(JsonNode order, String json) {
        return post("/api/orders/" + order.get("id").stringValue() + "/events", json);
    }

    JsonNode open(JsonNode order) throws Exception {
        return status(event(order, "{\"type\": \"OPEN\"}"), 200);
    }

    JsonNode order(JsonNode order) throws Exception {
        return get("/api/orders/" + order.get("id").stringValue());
    }

    @BeforeEach
    void productsAndParties() throws Exception {
        product(install);
        product(widget);
        party(acme, "ORGANIZATION", "\"name\": \"Acme " + suffix + "\"");
        party(bob, "PERSON", "\"givenName\": \"Bob\", \"familyName\": \"Jones " + suffix + "\"");
    }

    @Test
    void trackingAServiceReportsItsKind() throws Exception {
        JsonNode created = status(trackService(install, "{\"capacityManager\": \"twoWeeksAhead\"}"), 201);
        assertThat(created.get("kind").stringValue()).isEqualTo("SERVICE");
        JsonNode stock = stock(install);
        assertThat(stock.get("tracked").booleanValue()).isTrue();
        assertThat(stock.get("kind").stringValue()).isEqualTo("SERVICE");
        assertThat(stock.get("available").intValue()).isZero();
        assertThat(stock.get("reserved").intValue()).isZero();
        assertThat(stock.get("heldBack").intValue()).isZero();
        assertThat(stock.get("needsRestock").booleanValue()).isFalse();
        assertThat(stock.get("releasedBy").stringValue()).isEqualTo("Puts a slot on sale 14 days before it starts");
    }

    @Test
    void aServiceWithoutACapacityManagerHasEverySlotOnSale() throws Exception {
        status(trackService(install, "{}"), 201);
        slot(inDays(30));
        JsonNode stock = stock(install);
        assertThat(stock.get("releasedBy").isNull()).isTrue();
        assertThat(stock.get("available").intValue()).isEqualTo(1);
        assertThat(stock.get("heldBack").intValue()).isZero();
    }

    @Test
    void goodsAndUntrackedProductsReportTheirKind() throws Exception {
        assertThat(stock(widget).get("kind").isNull()).isTrue();
        status(put("/api/products/" + widget + "/inventory", "{}"), 201);
        assertThat(stock(widget).get("kind").stringValue()).isEqualTo("GOODS");
    }

    @Test
    void trackingTwiceIsRefused() throws Exception {
        status(trackService(install, "{}"), 201);
        status(trackService(install, "{}"), 409);
        status(put("/api/products/" + widget + "/inventory", "{}"), 201);
        status(trackService(widget, "{}"), 409);
    }

    @Test
    void anUnknownCapacityManagerIsRefused() throws Exception {
        status(trackService(install, "{\"capacityManager\": \"nobody\"}"), 400);
        assertThat(stock(install).get("tracked").booleanValue()).isFalse();
    }

    @Test
    void anUnknownProductIs404() throws Exception {
        status(trackService("NOPE-" + suffix, "{}"), 404);
    }

    @Test
    void listsTheCapacityManagers() throws Exception {
        JsonNode managers = get("/api/capacity-managers");
        assertThat(managers.valueStream().filter(m -> m.get("name").stringValue().equals("twoWeeksAhead")))
                .singleElement()
                .satisfies(m -> assertThat(m.get("description").stringValue())
                        .isEqualTo("Puts a slot on sale 14 days before it starts"));
    }

    @Test
    void goodsStockCantBeAddedToAService() throws Exception {
        status(trackService(install, "{}"), 201);
        assertThat(status(post("/api/products/" + install + "/stock", "{\"count\": 1}"), 409).get("detail")
                .stringValue()).contains("is a service: schedule slots instead");
    }

    @Test
    void goodsTrackingOfAServiceIsRefused() throws Exception {
        status(trackService(install, "{}"), 201);
        status(put("/api/products/" + install + "/inventory", "{}"), 409);
        assertThat(stock(install).get("kind").stringValue()).isEqualTo("SERVICE");
    }

    @Test
    void aServiceCanHaveAPeriodOfOperationAndACancellationRule() throws Exception {
        status(trackService(install, """
                {"operatesFrom": "2026-01-01T00:00:00Z", "operatesUntil": "2030-01-01T00:00:00Z",
                 "cancellation": {"name": "unpaid", "condition": "NOT paid"}}"""), 201);
        assertThat(stock(install).get("kind").stringValue()).isEqualTo("SERVICE");
    }

    @Test
    void schedulesSlotsNumberedInSequence() throws Exception {
        tracked();
        Instant start = inDays(1);
        JsonNode added = status(addSlots(install, """
                {"start": "%s", "minutes": 60, "count": 3, "everyMinutes": 120}""".formatted(start)), 200);
        assertThat(added.valueStream().map(s -> s.get("serial").stringValue()))
                .containsExactly(install + "-0001", install + "-0002", install + "-0003");
        assertThat(added.get(2).get("scheduledStart").stringValue())
                .isEqualTo(start.plus(Duration.ofHours(4)).toString());
        assertThat(added.get(2).get("scheduledEnd").stringValue())
                .isEqualTo(start.plus(Duration.ofHours(5)).toString());
        assertThat(added.get(0).get("status").stringValue()).isEqualTo("SCHEDULED");
        assertThat(added.get(0).get("booking").isNull()).isTrue();
        assertThat(slot(inDays(2)).get("serial").stringValue()).isEqualTo(install + "-0004");
    }

    @Test
    void slotsBeyondTwoWeeksAreHeldBack() throws Exception {
        tracked();
        String soon = slot(inDays(1)).get("serial").stringValue();
        String later = slot(inDays(20)).get("serial").stringValue();
        assertThat(slotNamed(soon).get("onSale").booleanValue()).isTrue();
        assertThat(slotNamed(later).get("onSale").booleanValue()).isFalse();
        JsonNode stock = stock(install);
        assertThat(stock.get("available").intValue()).isEqualTo(1);
        assertThat(stock.get("heldBack").intValue()).isEqualTo(1);
        assertThat(stock.get("reserved").intValue()).isZero();
    }

    @Test
    void slotBoundsAreChecked() throws Exception {
        tracked();
        String start = inDays(1).toString();
        for (String bad : List.of("\"minutes\": 60, \"count\": 0", "\"minutes\": 60, \"count\": 201",
                "\"minutes\": 0, \"count\": 1", "\"minutes\": 1441, \"count\": 1",
                "\"minutes\": 60, \"count\": 2, \"everyMinutes\": 59")) {
            status(addSlots(install, "{\"start\": \"%s\", %s}".formatted(start, bad)), 400);
        }
        status(addSlots(install, "{\"minutes\": 60, \"count\": 1}"), 400);
        assertThat(slots()).isEmpty();
    }

    @Test
    void aSlotOutsideThePeriodOfOperationIsRefused() throws Exception {
        status(trackService(install, """
                {"operatesFrom": "%s", "operatesUntil": "%s"}""".formatted(inDays(0), inDays(10))), 201);
        status(addSlots(install, "{\"start\": \"%s\", \"minutes\": 60, \"count\": 1}".formatted(inDays(12))),
                400);
        assertThat(slots()).isEmpty();
    }

    @Test
    void slotsOfGoodsAreRefusedAndOfUntrackedProductsAre404() throws Exception {
        String body = "{\"start\": \"%s\", \"minutes\": 60, \"count\": 1}".formatted(inDays(1));
        status(addSlots(install, body), 404);
        status(put("/api/products/" + widget + "/inventory", "{}"), 201);
        status(addSlots(widget, body), 409);
        status(mvc.get().uri("/api/products/" + widget + "/slots").exchange(), 409);
    }

    @Test
    void listsOnlyTheWindow() throws Exception {
        tracked();
        slot(inDays(1));
        slot(inDays(30));
        assertThat(slots()).hasSize(1);
        JsonNode wide = get("/api/products/" + install + "/slots?from=" + inDays(0) + "&to=" + inDays(40));
        assertThat(wide).hasSize(2);
    }

    @Test
    void reschedulingBeyondTheHorizonHoldsTheSlotBack() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        JsonNode moved = status(slotEvent(serial, """
                {"type": "RESCHEDULE", "start": "%s", "end": "%s"}""".formatted(inDays(20), inDays(20.1))), 200);
        assertThat(moved.get("scheduledStart").stringValue()).isEqualTo(inDays(20).toString());
        assertThat(moved.get("onSale").booleanValue()).isFalse();
        assertThat(stock(install).get("heldBack").intValue()).isEqualTo(1);
    }

    @Test
    void startThenCompleteASlot() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        JsonNode started = status(slotEvent(serial, "{\"type\": \"START\"}"), 200);
        assertThat(started.get("status").stringValue()).isEqualTo("EXECUTING");
        assertThat(started.get("start").isNull()).isFalse();
        assertThat(started.get("onSale").booleanValue()).isFalse();
        JsonNode completed = status(slotEvent(serial, "{\"type\": \"COMPLETE\"}"), 200);
        assertThat(completed.get("status").stringValue()).isEqualTo("COMPLETED");
        assertThat(completed.get("end").isNull()).isFalse();
    }

    @Test
    void cancellingASlotTakesItOffSale() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        assertThat(status(slotEvent(serial, "{\"type\": \"CANCEL\"}"), 200).get("status").stringValue())
                .isEqualTo("CANCELLED");
        assertThat(stock(install).get("available").intValue()).isZero();
        assertThat(stock(install).get("heldBack").intValue()).isZero();
    }

    @Test
    void completingAScheduledSlotIsRefused() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        status(slotEvent(serial, "{\"type\": \"COMPLETE\"}"), 409);
        status(slotEvent(serial, "{\"type\": \"FLY\"}"), 400);
        assertThat(slotNamed(serial).get("status").stringValue()).isEqualTo("SCHEDULED");
    }

    @Test
    void anUnknownSlotIs404() throws Exception {
        tracked();
        status(slotEvent(install + "-9999", "{\"type\": \"START\"}"), 404);
    }

    @Test
    void openingAnOrderBooksTheFirstSlotScheduledThatIsOnSale() throws Exception {
        tracked();
        slot(inDays(20));
        JsonNode earliest = slot(inDays(1));
        JsonNode later = slot(inDays(2));
        JsonNode sale = salesOrder(install, 1);
        JsonNode booked = open(sale).get("stock").get(0);
        assertThat(booked.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(booked.get("slots")).singleElement().satisfies(slot -> {
            assertThat(slot.get("serial").stringValue()).isEqualTo(earliest.get("serial").stringValue());
            assertThat(slot.get("scheduledStart").stringValue()).isEqualTo(inDays(1).toString());
            assertThat(slot.get("scheduledEnd").stringValue()).isEqualTo(inDays(1).plus(Duration.ofHours(2)).toString());
            assertThat(slot.get("status").stringValue()).isEqualTo("SCHEDULED");
        });
        JsonNode listed = slotNamed(earliest.get("serial").stringValue());
        assertThat(listed.get("booking").get("orderId").stringValue()).isEqualTo(sale.get("id").stringValue());
        assertThat(listed.get("onSale").booleanValue()).isFalse();
        assertThat(slotNamed(later.get("serial").stringValue()).get("booking").isNull()).isTrue();
        JsonNode stock = stock(install);
        assertThat(stock.get("reserved").intValue()).isEqualTo(1);
        assertThat(stock.get("available").intValue()).isEqualTo(1);
        assertThat(stock.get("heldBack").intValue()).isEqualTo(1);
    }

    @Test
    void slotsAreBookedInTheOrderTheyWereScheduledNotByTime() throws Exception {
        tracked();
        JsonNode scheduledFirst = slot(inDays(2));
        slot(inDays(1));
        assertThat(open(salesOrder(install, 1)).get("stock").get(0).get("slots").get(0).get("serial").stringValue())
                .isEqualTo(scheduledFirst.get("serial").stringValue());
    }

    @Test
    void goodsOnAnOrderHaveNoSlots() throws Exception {
        status(put("/api/products/" + widget + "/inventory", "{}"), 201);
        status(post("/api/products/" + widget + "/stock", "{\"count\": 2}"), 200);
        assertThat(open(salesOrder(widget, 1)).get("stock").get(0).get("slots")).isEmpty();
    }

    @Test
    void heldBackSlotsAreNeverBooked() throws Exception {
        tracked();
        slot(inDays(1));
        slot(inDays(20));
        slot(inDays(21));
        JsonNode waiting = open(salesOrder(install, 2)).get("stock").get(0);
        assertThat(waiting.get("state").stringValue()).isEqualTo("WAITING");
        assertThat(waiting.get("waitingPosition").intValue()).isEqualTo(1);
        assertThat(waiting.get("slots")).isEmpty();
        assertThat(stock(install).get("reserved").intValue()).isZero();
    }

    @Test
    void aNewSlotServesTheWaitingList() throws Exception {
        tracked();
        slot(inDays(1));
        JsonNode sale = salesOrder(install, 2);
        open(sale);
        slot(inDays(3));
        JsonNode booked = order(sale).get("stock").get(0);
        assertThat(booked.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(booked.get("slots")).hasSize(2);
    }

    @Test
    void despatchingDeliversTheBooking() throws Exception {
        tracked();
        slot(inDays(1));
        JsonNode sale = salesOrder(install, 1);
        String line = open(sale).get("lines").get(0).get("id").stringValue();
        status(event(sale, """
                {"type": "DESPATCH", "despatchIdentifier": "d-%s", "lines": [{"line": "%s", "quantity": 1}]}
                """.formatted(UUID.randomUUID(), line)), 200);
        assertThat(order(sale).get("stock").get(0).get("state").stringValue()).isEqualTo("FULFILLED");
        assertThat(slots()).isEmpty();
        assertThat(stock(install).get("reserved").intValue()).isZero();
    }

    @Test
    void cancellingBeforePaymentFreesTheSlot() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        JsonNode sale = salesOrder(install, 1);
        open(sale);
        status(event(sale, "{\"type\": \"CANCEL\", \"reason\": \"changed plans\"}"), 200);
        JsonNode freed = slotNamed(serial);
        assertThat(freed.get("booking").isNull()).isTrue();
        assertThat(freed.get("onSale").booleanValue()).isTrue();
    }

    @Test
    void closingWhileBookedIsRefused() throws Exception {
        tracked();
        slot(inDays(1));
        JsonNode sale = salesOrder(install, 1);
        open(sale);
        status(event(sale, "{\"type\": \"CLOSE\"}"), 409);
        assertThat(order(sale).get("status").stringValue()).isEqualTo("OPEN");
    }

    @Test
    void reschedulingABookedSlotKeepsTheBooking() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        JsonNode sale = salesOrder(install, 1);
        open(sale);
        JsonNode moved = status(slotEvent(serial, """
                {"type": "RESCHEDULE", "start": "%s", "end": "%s"}""".formatted(inDays(5), inDays(5.1))), 200);
        assertThat(moved.get("booking").get("orderId").stringValue()).isEqualTo(sale.get("id").stringValue());
        assertThat(order(sale).get("stock").get(0).get("slots").get(0).get("scheduledStart").stringValue())
                .isEqualTo(inDays(5).toString());
    }

    @Test
    void aSlotThatAlreadyStartedIsNeitherOnSaleNorHeldBackNorBooked() throws Exception {
        tracked();
        slot(inDays(-1));
        JsonNode stock = stock(install);
        assertThat(stock.get("available").intValue()).isZero();
        assertThat(stock.get("heldBack").intValue()).isZero();
        assertThat(open(salesOrder(install, 1)).get("stock").get(0).get("state").stringValue()).isEqualTo("WAITING");
    }

    // ---- bug-fix batch (#95, #96, #100) ----

    @Test
    void aSlotReleasedOverTimeServesTheWaitingList() throws Exception {
        tracked();
        slot(inDays(20));
        JsonNode sale = salesOrder(install, 1);
        assertThat(open(sale).get("stock").get(0).get("state").stringValue()).isEqualTo("WAITING");
        orderStock.serveWaitingList(inDays(1)); // still beyond two weeks
        assertThat(order(sale).get("stock").get(0).get("state").stringValue()).isEqualTo("WAITING");
        orderStock.serveWaitingList(inDays(7));
        JsonNode booked = order(sale).get("stock").get(0);
        assertThat(booked.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(booked.get("slots")).hasSize(1);
    }

    @Test
    void theWaitingListIsServedInOrder() throws Exception {
        tracked();
        slot(inDays(20));
        JsonNode two = salesOrder(install, 2);
        open(two);
        JsonNode one = salesOrder(install, 1);
        open(one);
        orderStock.serveWaitingList(inDays(7)); // the first wants two; the second waits behind it
        waitingListServer.serve(); // what runs every minute: nothing is released now either
        assertThat(order(two).get("stock").get(0).get("waitingPosition").intValue()).isEqualTo(1);
        assertThat(order(one).get("stock").get(0).get("waitingPosition").intValue()).isEqualTo(2);
    }

    @Test
    void aCancelledBookedSlotRequeuesTheOrderForTheNextSlot() throws Exception {
        tracked();
        String first = slot(inDays(1)).get("serial").stringValue();
        String second = slot(inDays(2)).get("serial").stringValue();
        JsonNode sale = salesOrder(install, 1);
        open(sale);
        status(event(sale, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"2.00\", \"currency\": \"GBP\"}"), 200);
        status(slotEvent(first, "{\"type\": \"CANCEL\"}"), 200);
        JsonNode stock = order(sale).get("stock").get(0);
        assertThat(stock.get("state").stringValue()).isEqualTo("RESERVED");
        assertThat(stock.get("slots").get(0).get("serial").stringValue()).isEqualTo(second);
        String line = order(sale).get("lines").get(0).get("id").stringValue();
        status(event(sale, """
                {"type": "DESPATCH", "despatchIdentifier": "d-%s", "lines": [{"line": "%s", "quantity": 1}]}
                """.formatted(UUID.randomUUID(), line)), 200);
    }

    @Test
    void aCancelledBookedSlotWithNoOtherPutsThePaidOrderBackOnTheWaitingList() throws Exception {
        tracked();
        String only = slot(inDays(1)).get("serial").stringValue();
        JsonNode sale = salesOrder(install, 1);
        open(sale);
        status(event(sale, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"2.00\", \"currency\": \"GBP\"}"), 200);
        status(slotEvent(only, "{\"type\": \"CANCEL\"}"), 200);
        JsonNode stock = order(sale).get("stock").get(0);
        assertThat(stock.get("state").stringValue()).isEqualTo("WAITING");
        assertThat(stock.get("waitingPosition").intValue()).isEqualTo(1);
        slot(inDays(3)); // a new slot serves it
        assertThat(order(sale).get("stock").get(0).get("state").stringValue()).isEqualTo("RESERVED");
    }

    @Test
    void aRescheduleIntoThePastIs400() throws Exception {
        tracked();
        String serial = slot(inDays(1)).get("serial").stringValue();
        Instant past = Instant.now().minus(Duration.ofHours(1));
        JsonNode refused = status(slotEvent(serial, """
                {"type": "RESCHEDULE", "start": "%s", "end": "%s"}""".formatted(past, inDays(1))), 400);
        assertThat(refused.get("detail").stringValue()).contains("can't be rescheduled to start in the past");
        Instant thisMinute = Instant.now().truncatedTo(ChronoUnit.MINUTES); // what a datetime picker sends for "now"
        status(slotEvent(serial, """
                {"type": "RESCHEDULE", "start": "%s", "end": "%s"}""".formatted(thisMinute, inDays(1))), 200);
        Instant soon = Instant.now().plus(Duration.ofMinutes(1));
        status(slotEvent(serial, """
                {"type": "RESCHEDULE", "start": "%s", "end": "%s"}""".formatted(soon, inDays(1))), 200);
    }
}
