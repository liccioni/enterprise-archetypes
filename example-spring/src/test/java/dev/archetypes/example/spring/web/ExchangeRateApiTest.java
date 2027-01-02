package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Currencies, exchange rate types, rates and conversions over the API (Phase 18a, §11.8). Each test works in its own
 * far-off year so its rates don't overlap another test's.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExchangeRateApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AtomicInteger YEARS = new AtomicInteger(4000);

    @Autowired
    MockMvcTester mvc;

    final int year = YEARS.getAndIncrement();

    String at(int month) {
        return "%d-%02d-01T00:00:00Z".formatted(year, month);
    }

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static JsonNode status(MvcTestResult result, int expected) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(expected);
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    JsonNode rate(String from, String to, String rate, int fromMonth, int toMonth, String type) throws Exception {
        return status(post("/api/exchange-rates", """
                {"from": "%s", "to": "%s", "rate": "%s", "validFrom": "%s", "validTo": "%s"%s}
                """.formatted(from, to, rate, at(fromMonth), at(toMonth),
                type == null ? "" : ", \"type\": \"" + type + "\"")), 201);
    }

    String type() throws Exception {
        String id = "card-" + UUID.randomUUID().toString().substring(0, 8);
        status(post("/api/exchange-rate-types", "{\"identifier\": \"%s\", \"description\": \"card networks\"}"
                .formatted(id)), 201);
        return id;
    }

    @Test
    void listsTheRegisteredCurrencies() throws Exception {
        JsonNode currencies = status(mvc.get().uri("/api/currencies").exchange(), 200);
        assertThat(currencies.valueStream().map(c -> c.get("code").stringValue())).containsExactly("GBP", "EUR", "USD");
        JsonNode gbp = currencies.get(0);
        assertThat(gbp.get("symbol").stringValue()).isEqualTo("£");
        assertThat(gbp.get("minorUnitSymbol").stringValue()).isEqualTo("p");
        assertThat(gbp.get("ratio").stringValue()).isEqualTo("100");
        assertThat(gbp.get("name").stringValue()).isNotBlank();
    }

    @Test
    void addsAndListsTypes() throws Exception {
        String id = type();
        JsonNode types = status(mvc.get().uri("/api/exchange-rate-types").exchange(), 200);
        assertThat(types.valueStream().filter(t -> t.get("identifier").stringValue().equals(id)))
                .singleElement().satisfies(t -> {
                    assertThat(t.get("description").stringValue()).isEqualTo("card networks");
                    assertThat(t.get("validFrom").isNull()).isTrue();
                });
        status(post("/api/exchange-rate-types", "{\"identifier\": \"%s\"}".formatted(id)), 409);
        status(post("/api/exchange-rate-types", "{}"), 400);
    }

    @Test
    void addsARateAndFiltersRates() throws Exception {
        String card = type();
        JsonNode added = rate("GBP", "USD", "1.27", 1, 3, null);
        assertThat(added.get("rate").stringValue()).isEqualTo("1.27");
        assertThat(added.get("validFrom").stringValue()).isEqualTo(at(1));
        assertThat(added.get("type").isNull()).isTrue();
        rate("GBP", "USD", "1.28", 3, 5, null);
        rate("GBP", "USD", "1.24", 1, 3, card);
        JsonNode typed = status(mvc.get().uri("/api/exchange-rates").param("type", card).exchange(), 200);
        assertThat(typed).singleElement().satisfies(r -> assertThat(r.get("rate").stringValue()).isEqualTo("1.24"));
        JsonNode pair = status(mvc.get().uri("/api/exchange-rates").param("from", "GBP").param("to", "USD")
                .exchange(), 200);
        assertThat(pair.valueStream().map(r -> r.get("validFrom").stringValue()))
                .contains(at(3), at(1)).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(status(mvc.get().uri("/api/exchange-rates").exchange(), 200).size())
                .isGreaterThanOrEqualTo(3);
    }

    @Test
    void anOverlappingRateIs409() throws Exception {
        rate("GBP", "EUR", "1.17", 1, 3, null);
        JsonNode problem = status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "1.18", "validFrom": "%s", "validTo": "%s"}
                """.formatted(at(2), at(4))), 409);
        assertThat(problem.get("detail").stringValue())
                .contains("already applies from %d-01-01 to %d-03-01".formatted(year, year))
                .doesNotContain("ValidityPeriod");
    }

    @Test
    void aRateTheTableCantHoldIs400AndLeavesTheRatesReadable() throws Exception {
        status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "0.0000000001", "validFrom": "%s"}""".formatted(at(1))), 400);
        status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "12345678901", "validFrom": "%s"}""".formatted(at(1))), 400);
        status(mvc.get().uri("/api/exchange-rates").exchange(), 200);
        assertThat(rate("GBP", "EUR", "1.123456789", 1, 3, null).get("rate").stringValue()).isEqualTo("1.123456789");
    }

    @Test
    void anUnknownTypeIs400() throws Exception {
        status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "1.17", "validFrom": "%s", "type": "nobody"}
                """.formatted(at(1))), 400);
    }

    @Test
    void aBadRateIs400() throws Exception {
        status(post("/api/exchange-rates", "{\"from\": \"GBP\", \"to\": \"EUR\", \"rate\": \"0\"}"), 400);
        status(post("/api/exchange-rates", "{\"from\": \"GBP\", \"to\": \"GBP\", \"rate\": \"1\"}"), 400);
        status(post("/api/exchange-rates", "{\"from\": \"GBP\", \"to\": \"XXX\", \"rate\": \"1\"}"), 400);
        status(post("/api/exchange-rates", "{\"from\": \"GBP\", \"to\": \"EUR\"}"), 400);
    }

    @Test
    void convertsAtTheRateValidThen() throws Exception {
        rate("GBP", "USD", "1.27", 1, 3, null);
        JsonNode conversion = status(mvc.get().uri("/api/conversions").param("amount", "100").param("from", "GBP")
                .param("to", "USD").param("at", at(2)).exchange(), 200);
        assertThat(conversion.get("amount").get("amount").stringValue()).isEqualTo("100");
        assertThat(conversion.get("converted").get("amount").stringValue()).isEqualTo("127");
        assertThat(conversion.get("converted").get("currency").stringValue()).isEqualTo("USD");
        assertThat(conversion.get("rate").get("rate").stringValue()).isEqualTo("1.27");
    }

    @Test
    void noRateIs404() throws Exception {
        JsonNode problem = status(mvc.get().uri("/api/conversions").param("amount", "100").param("from", "GBP")
                .param("to", "USD").param("at", at(7)).exchange(), 404);
        assertThat(problem.get("detail").stringValue()).contains("GBP").contains("USD");
        JsonNode typed = status(mvc.get().uri("/api/conversions").param("amount", "100").param("from", "GBP")
                .param("to", "USD").param("at", at(7)).param("type", "card").exchange(), 404);
        assertThat(typed.get("detail").stringValue()).contains("GBP→USD card");
    }

    @Test
    void convertsWithATypedRate() throws Exception {
        String card = type();
        rate("GBP", "USD", "1.24", 1, 3, card);
        JsonNode conversion = status(mvc.get().uri("/api/conversions").param("amount", "10").param("from", "GBP")
                .param("to", "USD").param("at", at(2)).param("type", card).exchange(), 200);
        assertThat(conversion.get("converted").get("amount").stringValue()).isEqualTo("12.4");
        assertThat(conversion.get("rate").get("type").stringValue()).isEqualTo(card);
    }

    @Test
    void anUnknownCurrencyOrBadAmountIs400() throws Exception {
        status(mvc.get().uri("/api/conversions").param("amount", "1").param("from", "GBP").param("to", "XXX")
                .exchange(), 400);
        status(mvc.get().uri("/api/conversions").param("amount", "lots").param("from", "GBP").param("to", "USD")
                .exchange(), 400);
    }

    @Test
    void conversionDefaultsToNow() throws Exception {
        // the demo's rates aren't seeded in this context, so now has no GBP→EUR rate unless a test adds one far off
        status(mvc.get().uri("/api/conversions").param("amount", "1").param("from", "EUR").param("to", "USD")
                .exchange(), 404);
    }

    @Test
    void convertingACurrencyToItselfIsTheIdentity() throws Exception {
        JsonNode conversion = status(mvc.get().uri("/api/conversions").param("amount", "12.5").param("from", "GBP")
                .param("to", "GBP").exchange(), 200);
        assertThat(conversion.get("converted").get("amount").stringValue()).isEqualTo("12.5");
        assertThat(conversion.get("converted").get("currency").stringValue()).isEqualTo("GBP");
        JsonNode rate = conversion.get("rate");
        assertThat(rate.get("rate").stringValue()).isEqualTo("1");
        assertThat(rate.get("from").stringValue()).isEqualTo("GBP");
        assertThat(rate.get("to").stringValue()).isEqualTo("GBP");
        assertThat(rate.get("id").isNull()).isTrue();
        assertThat(rate.get("validFrom").isNull()).isTrue();
    }

    @Test
    void endsARateSoALaterOneCanBeAdded() throws Exception {
        String own = type(); // a type of its own, so the open-ended rate blocks no other test
        JsonNode open = status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "1.17", "validFrom": "%s", "type": "%s"}
                """.formatted(at(1), own)), 201);
        String id = open.get("id").stringValue();
        assertThat(id).isNotBlank();
        status(post("/api/exchange-rates", """
                {"from": "GBP", "to": "EUR", "rate": "1.18", "validFrom": "%s", "validTo": "%s", "type": "%s"}
                """.formatted(at(3), at(5), own)), 409);
        JsonNode ended = status(post("/api/exchange-rates/" + id + "/end", "{\"validTo\": \"%s\"}".formatted(at(3))),
                200);
        assertThat(ended.get("id").stringValue()).isEqualTo(id);
        assertThat(ended.get("validTo").stringValue()).isEqualTo(at(3));
        rate("GBP", "EUR", "1.18", 3, 5, own);
        JsonNode listed = status(mvc.get().uri("/api/exchange-rates").param("type", own).exchange(), 200);
        assertThat(listed.valueStream().map(r -> r.get("id").stringValue())).contains(id).hasSize(2);
    }

    @Test
    void aRateCantEndBeforeItStartsOrLaterThanItEnds() throws Exception {
        String id = rate("GBP", "USD", "1.27", 2, 4, null).get("id").stringValue();
        JsonNode early = status(post("/api/exchange-rates/" + id + "/end", "{\"validTo\": \"%s\"}".formatted(at(1))),
                400);
        assertThat(early.get("detail").stringValue()).contains("before it starts");
        status(post("/api/exchange-rates/" + id + "/end", "{\"validTo\": \"%s\"}".formatted(at(2))), 400);
        status(post("/api/exchange-rates/" + id + "/end", "{\"validTo\": \"%s\"}".formatted(at(6))), 400);
        status(post("/api/exchange-rates/" + id + "/end", "{}"), 400);
    }

    @Test
    void endingAnUnknownRateIs404() throws Exception {
        status(post("/api/exchange-rates/" + UUID.randomUUID() + "/end", "{\"validTo\": \"%s\"}".formatted(at(1))),
                404);
    }
}
