package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.CurrencyConverter;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * With the demo on, there are exchange rates to show (Phase 18a): a card-network rate type, untyped GBP→EUR and GBP→USD
 * rates now and before, and a card rate now, so the demo's orders can be shown in another currency. Its own context, as
 * in {@link InventoryRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=exchange-rates-runner-test"})
@AutoConfigureMockMvc
class ExchangeRatesRunnerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    CurrencyConverter converter;

    @Autowired
    CurrencyRegistry currencies;

    @Autowired
    MockMvcTester mvc;

    private String rateAt(String to, String type, Instant at) {
        return converter.exchangeRateAt(currencies.currency("GBP"), currencies.currency(to), type, at)
                .map(rate -> rate.rate().toPlainString()).orElse(null);
    }

    @Test
    void ratesForTheDemo() {
        Instant now = Instant.now();
        Instant before = now.minus(Duration.ofDays(45));
        assertThat(converter.findExchangeRateType("card")).hasValueSatisfying(
                type -> assertThat(type.description()).isEqualTo("Rates a card network applies"));
        assertThat(rateAt("EUR", null, now)).isEqualTo("1.17");
        assertThat(rateAt("USD", null, now)).isEqualTo("1.27");
        assertThat(rateAt("EUR", null, before)).isEqualTo("1.16");
        assertThat(rateAt("USD", null, before)).isEqualTo("1.25");
        assertThat(rateAt("USD", "card", now)).isEqualTo("1.24");
        assertThat(rateAt("USD", null, Instant.parse("2026-12-04T11:00:00Z"))).isNotNull();
    }

    @Test
    void theWidgetSaleShowsInDollarsAndItsCardOnlyByItsLastFour() throws Exception {
        JsonNode list = JSON.readTree(mvc.get().uri("/api/orders").exchange().getResponse().getContentAsString());
        JsonNode sale = null;
        for (JsonNode summary : list) {
            JsonNode order = JSON.readTree(mvc.get().uri("/api/orders/" + summary.get("id").stringValue())
                    .param("currency", "USD").exchange().getResponse().getContentAsString());
            if (order.get("history").toString().contains("by card (Visa •••• 1111)")) {
                sale = order;
            }
        }
        assertThat(sale).as("the widget sale").isNotNull();
        assertThat(sale.get("converted").get("rate").stringValue()).isIn("1.25", "1.27"); // which band depends on today
        assertThat(sale.get("converted").get("total").get("currency").stringValue()).isEqualTo("USD");
    }
}
