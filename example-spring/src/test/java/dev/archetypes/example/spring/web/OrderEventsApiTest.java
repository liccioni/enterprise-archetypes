package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * The order events past the demo's lifecycle (Phase 17, ch 9): discounts, invoices, payments and refunds on both sides,
 * amendments to lines, parties and terms, and the history that tells them.
 */
class OrderEventsApiTest extends OrderApiFixtures {

    // ---- money (Task 1) ----

    @Test
    void aPercentageDiscountLowersTheBalance() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode discounted = ok(order, """
                {"type": "DISCOUNT", "discounts": [{"kind": "PERCENTAGE", "percentage": "10",
                 "reason": "loyal customer"}]}""");
        assertThat(amount(discounted, "total")).isEqualTo("30");
        assertThat(amount(discounted, "discountedTotal")).isEqualTo("27");
        assertThat(amount(discounted, "balance")).isEqualTo("27");
        assertThat(discounted.get("discounts")).singleElement().satisfies(d -> {
            assertThat(d.get("kind").stringValue()).isEqualTo("PERCENTAGE");
            assertThat(d.get("percentage").stringValue()).isEqualTo("10");
            assertThat(d.get("reason").stringValue()).isEqualTo("loyal customer");
        });
    }

    @Test
    void aMonetaryDiscountAndItsWithdrawal() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode discounted = ok(order, """
                {"type": "DISCOUNT", "discounts": [{"kind": "MONETARY", "amount": "5", "currency": "GBP",
                 "reason": "damaged box"}]}""");
        assertThat(amount(discounted, "discountedTotal")).isEqualTo("25");
        assertThat(discounted.get("discounts").get(0).get("amount").get("amount").stringValue()).isEqualTo("5");
        JsonNode withdrawn = ok(order, """
                {"type": "DISCOUNT", "add": false, "discounts": [{"kind": "MONETARY", "amount": "5",
                 "currency": "GBP", "reason": "damaged box"}]}""");
        assertThat(withdrawn.get("discounts")).isEmpty();
        assertThat(amount(withdrawn, "discountedTotal")).isEqualTo("30");
    }

    @Test
    void aDiscountNeedsAKnownKindAndAtLeastOneDiscount() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, "{\"type\": \"DISCOUNT\", \"discounts\": [{\"kind\": \"FREE\", \"reason\": \"x\"}]}"), 400);
        status(event(order, "{\"type\": \"DISCOUNT\"}"), 400);
        assertThat(get(order).get("discounts")).isEmpty();
    }

    @Test
    void invoicingCountsTowardsAmountInvoicedNotPaid() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode invoiced = ok(order, """
                {"type": "INVOICE", "amount": "12", "currency": "GBP", "due": "2027-01-31"}""");
        assertThat(amount(invoiced, "amountInvoiced")).isEqualTo("12");
        assertThat(amount(invoiced, "amountPaid")).isEqualTo("0");
        JsonNode again = ok(order, "{\"type\": \"INVOICE\", \"amount\": \"18\", \"currency\": \"GBP\"}");
        assertThat(amount(again, "amountInvoiced")).isEqualTo("30");
    }

    @Test
    void aSalesOrderRefundsAfterPayment() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"10\", \"currency\": \"GBP\"}");
        JsonNode refunded = ok(order, "{\"type\": \"MAKE_REFUND\", \"amount\": \"4\", \"currency\": \"GBP\"}");
        assertThat(amount(refunded, "amountPaid")).isEqualTo("6");
    }

    @Test
    void aCancelledSalesOrderCanStillBeRefunded() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"30\", \"currency\": \"GBP\"}");
        ok(order, "{\"type\": \"CANCEL\", \"reason\": \"changed my mind\"}");
        JsonNode refunded = ok(order, "{\"type\": \"MAKE_REFUND\", \"amount\": \"30\", \"currency\": \"GBP\"}");
        assertThat(refunded.get("status").stringValue()).isEqualTo("CANCELLED");
        assertThat(amount(refunded, "amountPaid")).isEqualTo("0");
    }

    @Test
    void aPurchaseOrderPaysAndAcceptsRefunds() throws Exception {
        JsonNode order = opened(purchaseOrder());
        assertThat(amount(ok(order, "{\"type\": \"MAKE_PAYMENT\", \"amount\": \"30\", \"currency\": \"GBP\"}"),
                "amountPaid")).isEqualTo("30");
        assertThat(amount(ok(order, "{\"type\": \"ACCEPT_REFUND\", \"amount\": \"5\", \"currency\": \"GBP\"}"),
                "amountPaid")).isEqualTo("25");
    }

    @Test
    void eachSideTakesOnlyItsOwnPayments() throws Exception {
        JsonNode sale = opened(salesOrder());
        assertThat(event(sale, "{\"type\": \"MAKE_PAYMENT\", \"amount\": \"5\", \"currency\": \"GBP\"}")
                .getResponse().getStatus()).isBetween(400, 499);
        JsonNode purchase = opened(purchaseOrder());
        assertThat(event(purchase, "{\"type\": \"MAKE_REFUND\", \"amount\": \"5\", \"currency\": \"GBP\"}")
                .getResponse().getStatus()).isBetween(400, 499);
        assertThat(amount(get(sale), "amountPaid")).isEqualTo("0");
        assertThat(amount(get(purchase), "amountPaid")).isEqualTo("0");
    }

    @Test
    void anInvoiceInAnotherCurrencyIsRefused() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(event(order, "{\"type\": \"INVOICE\", \"amount\": \"5\", \"currency\": \"USD\"}")
                .getResponse().getStatus()).isBetween(400, 499);
        assertThat(amount(get(order), "amountInvoiced")).isEqualTo("0");
    }

    // ---- amendments (Task 2) ----

    static JsonNode line(JsonNode view, String id) {
        return view.get("lines").valueStream().filter(l -> l.get("id").stringValue().equals(id)).findFirst()
                .orElse(null);
    }

    @Test
    void amendingALineKeepsItsIdAndHistory() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, """
                {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 1}]}""");
        JsonNode amended = ok(order, """
                {"type": "AMEND_LINE", "target": "1", "reason": "wants more",
                 "newLine": {"productType": "%s", "quantity": 5, "taxes": [{"type": "VAT", "rate": "0"}]}}
                """.formatted(gizmo));
        assertThat(amended.get("lines")).hasSize(1);
        assertThat(line(amended, "1").get("numberOrdered").intValue()).isEqualTo(5);
        assertThat(line(amended, "1").get("numberOutstanding").intValue()).isEqualTo(4);
        assertThat(amount(amended, "total")).isEqualTo("50");
    }

    @Test
    void addingALineTakesTheNextIdAndRemovingOneDropsIt() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode added = ok(order, """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 2,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gadget));
        assertThat(line(added, "2").get("productType").stringValue()).isEqualTo(gadget);
        assertThat(amount(added, "total")).isEqualTo("38");
        ok(order, "{\"type\": \"AMEND_LINE\", \"target\": \"2\"}");
        JsonNode third = ok(order, """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gadget));
        assertThat(line(third, "2")).isNull();
        assertThat(line(third, "3")).isNotNull();
    }

    @Test
    void anAmendmentNeedsATargetOrALine() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, "{\"type\": \"AMEND_LINE\"}"), 400);
    }

    @Test
    void amendingAnOrderStillOpeningIsRefused() throws Exception {
        JsonNode order = salesOrder();
        status(event(order, "{\"type\": \"AMEND_TERMS\", \"terms\": \"x\"}"), 409);
    }

    @Test
    void amendingThePartyOfARole() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode amended = ok(order, """
                {"type": "AMEND_PARTY", "role": "PURCHASER", "party": "%s", "reason": "bought for Carol"}
                """.formatted(carol));
        assertThat(amended.get("parties").get("PURCHASER").get("id").stringValue()).isEqualTo(carol);
    }

    @Test
    void addingAndRemovingAnOptionalRole() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode added = ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"SALES_AGENT\", \"party\": \"%s\"}"
                .formatted(carol));
        assertThat(added.get("parties").has("SALES_AGENT")).isTrue();
        JsonNode removed = ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"SALES_AGENT\"}");
        assertThat(removed.get("parties").has("SALES_AGENT")).isFalse();
    }

    @Test
    void changingTheOrderReceiver() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode amended = ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"ORDER_RECEIVER\", \"party\": \"%s\"}"
                .formatted(carol));
        assertThat(amended.get("orderReceiver").get("id").stringValue()).isEqualTo(carol);
    }

    @Test
    void aLineReceiverIsSetOnALine() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"ORDER_LINE_RECEIVER\", \"party\": \"%s\"}"
                .formatted(carol)), 400);
        ok(order, """
                {"type": "AMEND_PARTY", "role": "ORDER_LINE_RECEIVER", "line": "1", "party": "%s"}""".formatted(carol));
    }

    @Test
    void anUnknownRoleOrPartyIsRefused() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"BOSS\", \"party\": \"%s\"}".formatted(carol)),
                400);
        status(event(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"VENDOR\", \"party\": \"nobody\"}"), 400);
        status(event(order, "{\"type\": \"AMEND_PARTY\"}"), 400);
    }

    @Test
    void settingAndClearingTerms() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(ok(order, "{\"type\": \"AMEND_TERMS\", \"terms\": \"Payment within 30 days\"}")
                .get("termsAndConditions").stringValue()).isEqualTo("Payment within 30 days");
        assertThat(ok(order, "{\"type\": \"AMEND_TERMS\"}").get("termsAndConditions").isNull()).isTrue();
    }

    @Test
    void anInvoiceAndAPaymentCanNameALineAndTheInvoiceAnswered() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, """
                {"type": "INVOICE", "amount": "10", "currency": "GBP", "line": "1", "invoiceIdentifier": "A-7"}""");
        JsonNode paid = ok(order, """
                {"type": "ACCEPT_PAYMENT", "amount": "10", "currency": "GBP", "line": "1", "invoiceIdentifier": "A-7"}""");
        assertThat(amount(paid, "amountPaid")).isEqualTo("10");
    }

    @Test
    void aDiscountAddedExplicitly() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(amount(ok(order, """
                {"type": "DISCOUNT", "add": true, "discounts": [{"kind": "PERCENTAGE", "percentage": "50",
                 "reason": "sale"}]}"""), "discountedTotal")).isEqualTo("15");
    }

    @Test
    void settingAndRemovingALineReceiver() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, """
                {"type": "AMEND_PARTY", "role": "ORDER_LINE_RECEIVER", "line": "1", "party": "%s"}""".formatted(carol));
        ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"ORDER_LINE_RECEIVER\", \"line\": \"1\"}");
    }

    @Test
    void aQuantityAmendmentKeepsTheLinesReceiver() throws Exception {
        JsonNode order = opened(salesOrder());
        JsonNode received = ok(order, """
                {"type": "AMEND_PARTY", "role": "ORDER_LINE_RECEIVER", "line": "1", "party": "%s"}""".formatted(carol));
        assertThat(line(received, "1").get("receiver").get("id").stringValue()).isEqualTo(carol);
        JsonNode amended = ok(order, """
                {"type": "AMEND_LINE", "target": "1", "reason": "wants one",
                 "newLine": {"productType": "%s", "quantity": 1, "taxes": [{"type": "VAT", "rate": "0"}]}}
                """.formatted(gizmo));
        assertThat(line(amended, "1").get("numberOrdered").intValue()).isEqualTo(1);
        assertThat(line(amended, "1").get("receiver").get("id").stringValue()).isEqualTo(carol);
    }

    // ---- history (Task 3) ----

    static java.util.List<String> summaries(JsonNode view) {
        return view.get("history").valueStream().map(h -> h.get("summary").stringValue()).toList();
    }

    @Test
    void theHistoryTellsASalesOrdersStory() throws Exception {
        JsonNode order = salesOrder();
        opened(order);
        ok(order, "{\"type\": \"AMEND_TERMS\", \"terms\": \"Payment within 30 days\"}");
        ok(order, """
                {"type": "DISCOUNT", "discounts": [{"kind": "PERCENTAGE", "percentage": "10", "reason": "loyal customer"},
                 {"kind": "MONETARY", "amount": "2", "currency": "GBP", "reason": "voucher"}]}""");
        ok(order, """
                {"type": "AMEND_LINE", "target": "1", "newLine": {"productType": "%s", "quantity": 5,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gizmo));
        ok(order, """
                {"type": "AMEND_LINE", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gadget));
        ok(order, "{\"type\": \"AMEND_LINE\", \"target\": \"2\"}");
        ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"PURCHASER\", \"party\": \"%s\"}".formatted(carol));
        ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"SALES_AGENT\", \"party\": \"%s\"}".formatted(supplier));
        ok(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"SALES_AGENT\"}");
        ok(order, """
                {"type": "AMEND_PARTY", "role": "ORDER_LINE_RECEIVER", "line": "1", "party": "%s"}""".formatted(carol));
        ok(order, "{\"type\": \"INVOICE\", \"amount\": \"12\", \"currency\": \"GBP\", \"due\": \"2027-01-31\"}");
        ok(order, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"10\", \"currency\": \"GBP\"}");
        ok(order, "{\"type\": \"MAKE_REFUND\", \"amount\": \"4\", \"currency\": \"GBP\"}");
        ok(order, """
                {"type": "DESPATCH", "despatchIdentifier": "D-1", "lines": [{"line": "1", "quantity": 2}]}""");
        ok(order, "{\"type\": \"AMEND_TERMS\"}");
        ok(order, "{\"type\": \"DISCOUNT\", \"add\": false, \"discounts\": [{\"kind\": \"PERCENTAGE\", "
                + "\"percentage\": \"10\", \"reason\": \"loyal customer\"}]}");
        JsonNode cancelled = ok(order, "{\"type\": \"CANCEL\", \"reason\": \"changed my mind\"}");
        assertThat(summaries(cancelled)).containsExactly(
                "Opened",
                "Terms set",
                "10% off (loyal customer), £2.00 off (voucher)",
                "Line 1 changed to 5 × " + gizmo,
                "Line 2 added: 1 × " + gadget,
                "Line 2 removed",
                "Purchaser is now Carol Smith " + suffix,
                "Sales agent is now Supplier " + suffix,
                "Sales agent removed",
                "Line 1 receiver is now Carol Smith " + suffix,
                "Invoice INV-1 for £12.00, due 31 Jan 2027",
                "Payment of £10.00 accepted",
                "Refund of £4.00 made",
                "Despatched 2 items (D-1)",
                "Terms removed",
                "Discounts withdrawn",
                "Cancelled: changed my mind");
        JsonNode first = cancelled.get("history").get(0);
        assertThat(first.get("index").intValue()).isZero();
        assertThat(first.get("type").stringValue()).isEqualTo("Open");
        assertThat(cancelled.get("history").get(10).get("identifier").stringValue()).isEqualTo("INV-1");
        assertThat(cancelled.get("history").get(13).get("identifier").stringValue()).isEqualTo("D-1");
        assertThat(cancelled.get("history").get(13).get("type").stringValue()).isEqualTo("Despatch");
        assertThat(first.get("identifier").isNull()).isTrue();
    }

    @Test
    void theHistoryTellsAPurchaseOrdersStory() throws Exception {
        JsonNode order = opened(purchaseOrder());
        ok(order, "{\"type\": \"INVOICE\", \"amount\": \"30\", \"currency\": \"GBP\"}");
        ok(order, "{\"type\": \"MAKE_PAYMENT\", \"amount\": \"30\", \"currency\": \"GBP\"}");
        ok(order, "{\"type\": \"ACCEPT_REFUND\", \"amount\": \"5\", \"currency\": \"GBP\"}");
        JsonNode received = ok(order, "{\"type\": \"RECEIPT\"}");
        ok(order, "{\"type\": \"ACCEPT_REFUND\", \"amount\": \"25\", \"currency\": \"GBP\"}");
        JsonNode closed = ok(order, "{\"type\": \"CLOSE\"}");
        String delivery = received.get("history").get(4).get("identifier").stringValue();
        assertThat(summaries(closed)).containsExactly(
                "Opened",
                "Invoice INV-1 for £30.00",
                "Payment of £30.00 made",
                "Refund of £5.00 accepted",
                "Received 3 items (" + delivery + ")",
                "Refund of £25.00 accepted",
                "Closed");
    }

    @Test
    void amendingSomethingTheOrderLacksIs404() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, "{\"type\": \"AMEND_PARTY\", \"role\": \"SALES_AGENT\"}"), 404);
        status(event(order, """
                {"type": "AMEND_LINE", "target": "9", "newLine": {"productType": "%s", "quantity": 1,
                 "taxes": [{"type": "VAT", "rate": "0"}]}}""".formatted(gizmo)), 404);
    }

    @Test
    void theOrderListShowsTotalsAsTheOrderDoes() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, """
                {"type": "DISCOUNT", "discounts": [{"kind": "PERCENTAGE", "percentage": "10", "reason": "loyal"}]}""");
        JsonNode row = status(mvc.get().uri("/api/orders").param("partyId", bob).exchange(), 200).get(0);
        assertThat(row.get("total").get("amount").stringValue()).isEqualTo("30");
        assertThat(row.get("discountedTotal").get("amount").stringValue()).isEqualTo("27");
    }
}
