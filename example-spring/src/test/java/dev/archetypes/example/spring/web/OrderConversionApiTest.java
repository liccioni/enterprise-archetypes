package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * An order's totals in another currency (Phase 18a), at the untyped rate valid when the order was created. This
 * context's only rate valid now is GBP→USD 1.25, added here; nothing adds a GBP→EUR rate valid now, so EUR has none.
 */
class OrderConversionApiTest extends OrderApiFixtures {

    @BeforeEach
    void aUsdRateValidNow() throws Exception {
        int status = post("/api/exchange-rates", """
                {"from": "GBP", "to": "USD", "rate": "1.25", "validFrom": "2026-01-01T00:00:00Z",
                 "validTo": "2100-01-01T00:00:00Z"}""").getResponse().getStatus();
        assertThat(status).isIn(201, 409); // added by the first test, already there for the rest
    }

    JsonNode in(JsonNode order, String currency) throws Exception {
        return status(mvc.get().uri("/api/orders/" + order.get("id").stringValue()).param("currency", currency)
                .exchange(), 200);
    }

    @Test
    void showsAnOrderInUsdAtItsDatesRate() throws Exception {
        JsonNode order = opened(salesOrder());
        ok(order, "{\"type\": \"ACCEPT_PAYMENT\", \"amount\": \"10\", \"currency\": \"GBP\"}");
        ok(order, "{\"type\": \"INVOICE\", \"amount\": \"20\", \"currency\": \"GBP\"}");
        JsonNode converted = in(order, "USD").get("converted");
        assertThat(converted.get("currency").stringValue()).isEqualTo("USD");
        assertThat(converted.get("rate").stringValue()).isEqualTo("1.25");
        assertThat(converted.get("rateValidFrom").stringValue()).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(converted.get("total").get("amount").stringValue()).isEqualTo("37.5");
        assertThat(converted.get("discountedTotal").get("amount").stringValue()).isEqualTo("37.5");
        assertThat(converted.get("amountInvoiced").get("amount").stringValue()).isEqualTo("25");
        assertThat(converted.get("amountPaid").get("amount").stringValue()).isEqualTo("12.5");
        assertThat(converted.get("balance").get("amount").stringValue()).isEqualTo("25");
        assertThat(converted.get("total").get("currency").stringValue()).isEqualTo("USD");
    }

    @Test
    void noRateGivesNullAmounts() throws Exception {
        JsonNode converted = in(opened(salesOrder()), "EUR").get("converted");
        assertThat(converted.get("currency").stringValue()).isEqualTo("EUR");
        assertThat(converted.get("rate").isNull()).isTrue();
        assertThat(converted.get("total").isNull()).isTrue();
        assertThat(converted.get("balance").isNull()).isTrue();
    }

    @Test
    void anUnpricedOrderConvertsToNullAmounts() throws Exception {
        JsonNode draft = status(post("/api/orders", "{\"kind\": \"SALES\"}"), 201);
        JsonNode converted = in(draft, "USD").get("converted");
        assertThat(converted.get("rate").isNull()).isTrue();
        assertThat(converted.get("total").isNull()).isTrue();
    }

    @Test
    void theOrdersOwnCurrencyIs400() throws Exception {
        JsonNode order = salesOrder();
        status(mvc.get().uri("/api/orders/" + order.get("id").stringValue()).param("currency", "GBP").exchange(),
                400);
    }

    @Test
    void anUnknownCurrencyIs400() throws Exception {
        JsonNode order = salesOrder();
        status(mvc.get().uri("/api/orders/" + order.get("id").stringValue()).param("currency", "XXX").exchange(),
                400);
    }

    @Test
    void noParameterNoConversion() throws Exception {
        assertThat(get(salesOrder()).get("converted").isNull()).isTrue();
    }
}
