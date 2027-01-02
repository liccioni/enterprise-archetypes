package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * How a payment or refund was made (Phase 18a, §11.10): cash, cheque or card, recorded on the event and named in the
 * history. A card is taken by its last four digits only, and only those are stored.
 */
class PaymentMethodApiTest extends OrderApiFixtures {

    static final String CARD = """
            {"type": "CARD", "association": "Visa", "last4": "4242", "nameOnCard": "B JONES", "expiry": "2029-08",
             "billingAddress": "2 Mill Road, Manchester"}""";

    static final String CHEQUE = """
            {"type": "CHEQUE", "chequeNumber": "000123", "accountName": "B Jones", "accountNumber": "12345678",
             "bankName": "Northern Bank", "bankAddress": "1 High Street, Leeds", "bankIdentificationNumber": "40-12-34",
             "payee": "Acme Ltd"}""";

    @Autowired
    JdbcTemplate jdbc;

    String pay(String type, String method) {
        return "{\"type\": \"%s\", \"amount\": \"10\", \"currency\": \"GBP\", \"method\": %s}".formatted(type, method);
    }

    static String last(JsonNode view) {
        JsonNode history = view.get("history");
        return history.get(history.size() - 1).get("summary").stringValue();
    }

    @Test
    void aPaymentByCash() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(last(ok(order, pay("ACCEPT_PAYMENT", "{\"type\": \"CASH\"}"))))
                .isEqualTo("Payment of £10.00 accepted by cash");
    }

    @Test
    void aPaymentByCheque() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(last(ok(order, pay("ACCEPT_PAYMENT", CHEQUE))))
                .isEqualTo("Payment of £10.00 accepted by cheque 000123");
    }

    @Test
    void aPaymentByCardStoresOnlyTheLastFour() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(last(ok(order, pay("ACCEPT_PAYMENT", CARD))))
                .isEqualTo("Payment of £10.00 accepted by card (Visa •••• 4242)");
        String events = jdbc.queryForObject("select events from orders where id = ?", String.class,
                order.get("id").stringValue());
        assertThat(events).contains("\"cardNumber\":\"•••• 4242\"").contains("2029-08-31T23:59:59Z");
    }

    @Test
    void aDatedChequeKeepsItsDate() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, pay("ACCEPT_PAYMENT", CHEQUE.replace("\"payee\"", "\"dateWritten\": \"2026-11-30T09:00:00Z\", \"payee\"")));
        String events = jdbc.queryForObject("select events from orders where id = ?", String.class,
                order.get("id").stringValue());
        assertThat(events).contains("\"dateWritten\":\"2026-11-30T09:00:00Z\"");
    }

    @Test
    void aRefundByCheque() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, pay("ACCEPT_PAYMENT", "{\"type\": \"CASH\"}"));
        assertThat(last(ok(order, pay("MAKE_REFUND", CHEQUE)))).isEqualTo("Refund of £10.00 made by cheque 000123");
    }

    @Test
    void aPurchasePaymentByCardAndARefundAccepted() throws Exception {
        JsonNode order = opened(purchaseOrder());
        assertThat(last(ok(order, pay("MAKE_PAYMENT", CARD))))
                .isEqualTo("Payment of £10.00 made by card (Visa •••• 4242)");
        assertThat(last(ok(order, pay("ACCEPT_REFUND", "{\"type\": \"CASH\"}"))))
                .isEqualTo("Refund of £10.00 accepted by cash");
    }

    @Test
    void last4MustBeFourDigits() throws Exception {
        JsonNode order = opened(salesOrder());
        for (String last4 : new String[] {"42 4", "abcd", "12345", "4111111111111111"}) {
            JsonNode problem = status(event(order, pay("ACCEPT_PAYMENT", CARD.replace("4242", last4))), 400);
            assertThat(problem.toString()).doesNotContain(last4); // a full number typed here is never echoed
        }
        status(event(order, pay("ACCEPT_PAYMENT", CARD.replace("2029-08", "August"))), 400);
        assertThat(get(order).get("amountPaid").get("amount").stringValue()).isEqualTo("0");
    }

    @Test
    void aCardNumberIsRefusedInTheNetworkAndNameFields() throws Exception {
        JsonNode order = opened(salesOrder());
        for (String number : new String[] {"4111111111111111", "4111 1111 1111 1111", "4111-1111-1111"}) {
            JsonNode network = status(event(order, pay("ACCEPT_PAYMENT", CARD.replace("Visa", number))), 400);
            assertThat(network.get("detail").stringValue()).contains("association").doesNotContain(number);
            JsonNode name = status(event(order, pay("ACCEPT_PAYMENT", CARD.replace("B JONES", "B JONES " + number))),
                    400);
            assertThat(name.get("detail").stringValue()).contains("nameOnCard").doesNotContain(number);
        }
        assertThat(get(order).get("amountPaid").get("amount").stringValue()).isEqualTo("0");
        // eleven digits, or a name, are fine
        assertThat(last(ok(order, pay("ACCEPT_PAYMENT", CARD.replace("Visa", "Visa 12345678901")))))
                .contains("Visa 12345678901");
    }

    @Test
    void aChequeNeedsItsFields() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, pay("ACCEPT_PAYMENT", CHEQUE.replace("\"payee\": \"Acme Ltd\"", "\"payee\": null"))),
                400);
        status(event(order, pay("ACCEPT_PAYMENT", "{\"type\": \"CARD\"}")), 400);
    }

    @Test
    void anUnknownMethodIs400() throws Exception {
        JsonNode order = opened(salesOrder());
        status(event(order, pay("ACCEPT_PAYMENT", "{\"type\": \"BITCOIN\"}")), 400);
        status(event(order, pay("ACCEPT_PAYMENT", "{}")), 400);
    }

    @Test
    void noMethodIsRecordedAsBefore() throws Exception {
        JsonNode order = opened(salesOrder());
        assertThat(last(ok(order, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"10\", \"currency\": \"GBP\"}")))
                .isEqualTo("Payment of £10.00 accepted");
    }
}
