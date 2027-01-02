package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;

/** Money divided by a quantity is a cost per unit (Phase 18b, Table 11.5). */
@SpringBootTest
@AutoConfigureMockMvc
class CostPerUnitApiTest {

    @Autowired
    MockMvcTester mvc;

    JsonNode divide(String amount, String currency, String quantity, String unit, int status) throws Exception {
        return UnitApiTest.status(mvc.get().uri("/api/cost-per-unit").param("amount", amount).param("currency", currency)
                .param("quantity", quantity).param("unit", unit).exchange(), status);
    }

    @Test
    void dividesMoneyByAQuantity() throws Exception {
        JsonNode hourly = divide("18.37", "GBP", "1", "man-hour", 200);
        assertThat(hourly.get("cost").get("amount").stringValue()).isEqualTo("18.37");
        assertThat(hourly.get("unit").get("name").stringValue()).isEqualTo("man-hour");
        assertThat(hourly.get("text").stringValue()).isEqualTo("£18.37 per man-hour");
        JsonNode perKilo = divide("10", "GBP", "4", "kg", 200);
        assertThat(perKilo.get("cost").get("amount").stringValue()).isEqualTo("2.5");
        assertThat(perKilo.get("text").stringValue()).isEqualTo("£2.50 per kg");
        assertThat(divide("12", "EUR", "3", "m^2", 200).get("text").stringValue()).isEqualTo("€4.00 per m^2");
    }

    @Test
    void aRateBelowTheMinorUnitShowsTwoSignificantDigits() throws Exception {
        assertThat(divide("10", "GBP", "3000", "kg", 200).get("text").stringValue()).isEqualTo("£0.0033 per kg");
        assertThat(divide("-10", "GBP", "3000", "kg", 200).get("text").stringValue()).isEqualTo("£-0.0033 per kg");
        assertThat(divide("1", "GBP", "200000", "kg", 200).get("text").stringValue()).isEqualTo("£0.000005 per kg");
        assertThat(divide("1", "GBP", "3", "kg", 200).get("text").stringValue()).isEqualTo("£0.33 per kg");
        assertThat(divide("0", "GBP", "3", "kg", 200).get("text").stringValue()).isEqualTo("£0.00 per kg");
    }

    @Test
    void aZeroQuantityIs400() throws Exception {
        assertThat(divide("10", "GBP", "0", "kg", 400).get("detail").stringValue()).contains("zero");
    }

    @Test
    void anUnknownCurrencyOrUnitIs400() throws Exception {
        divide("10", "XXX", "1", "kg", 400);
        divide("10", "GBP", "1", "nope", 400);
    }
}
