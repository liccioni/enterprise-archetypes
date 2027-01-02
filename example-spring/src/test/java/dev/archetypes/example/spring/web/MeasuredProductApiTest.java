package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/**
 * Products sold by measure (Phase 18b, §7.24): a preferred unit and the others a product may be sold in, its prices
 * per preferred unit, and a quote for a measured quantity converted to the preferred unit first. Each test makes its
 * own centimetre- and foot-like units, so tests sharing the database don't clash.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MeasuredProductApiTest {

    @Autowired
    MockMvcTester mvc;

    String cm;
    String ft;
    String id;

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    String unit(String name) throws Exception {
        String symbol = name + UUID.randomUUID().toString().substring(0, 6);
        UnitApiTest.status(post("/api/units", "{\"name\": \"%1$s\", \"symbol\": \"%1$s\"}".formatted(symbol)), 201);
        return symbol;
    }

    @BeforeEach
    void cable() throws Exception {
        cm = unit("cm");
        ft = unit("ft");
        UnitApiTest.status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"m\", \"factor\": \"0.01\"}".formatted(cm)), 201);
        UnitApiTest.status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"m\", \"factor\": \"0.3048\"}".formatted(ft)), 201);
        id = "CABLE-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode created = UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Speaker cable", "prices": [{"amount": "3.00", "currency": "GBP"}],
                 "measure": {"preferred": "m", "possible": ["%s", "%s"]}}""".formatted(id, cm, ft)), 201);
        assertThat(created.get("measure").get("preferred").get("symbol").stringValue()).isEqualTo("m");
    }

    JsonNode quote(String amount, String unit, int status) throws Exception {
        return UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", id).param("amount", amount)
                .param("unit", unit).exchange(), status);
    }

    JsonNode quoteIn(String currency, int status) throws Exception {
        return UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", id).param("amount", "1")
                .param("unit", "m").param("currency", currency).exchange(), status);
    }

    @Test
    void showsAMeasuredProduct() throws Exception {
        JsonNode cable = UnitApiTest.status(mvc.get().uri("/api/products/{id}", id).exchange(), 200);
        assertThat(cable.get("measure").get("preferred").get("name").stringValue()).isEqualTo("meter");
        assertThat(cable.get("measure").get("possible").valueStream().map(u -> u.get("symbol").stringValue()))
                .containsExactly(cm, ft);
        assertThat(cable.get("prices").get(0).get("perUnit").stringValue()).isEqualTo("£3.00 per m");
        JsonNode listed = UnitApiTest.status(mvc.get().uri("/api/products").exchange(), 200);
        assertThat(listed.valueStream().filter(p -> p.get("id").stringValue().equals(id))).singleElement()
                .satisfies(p -> assertThat(p.get("measure").isNull()).isFalse());
    }

    @Test
    void quotesInAnotherUnit() throws Exception {
        JsonNode quoted = quote("250", cm, 200);
        assertThat(quoted.get("quantity").get("amount").stringValue()).isEqualTo("250");
        assertThat(quoted.get("quantity").get("unit").stringValue()).isEqualTo(cm);
        assertThat(quoted.get("inPreferred").get("amount").stringValue()).isEqualTo("2.5");
        assertThat(quoted.get("inPreferred").get("unit").stringValue()).isEqualTo("m");
        assertThat(quoted.get("cost").get("amount").stringValue()).isEqualTo("7.5");
        assertThat(quoted.get("costPerUnit").stringValue()).isEqualTo("£3.00 per m");
        assertThat(quoted.get("price").get("amount").get("amount").stringValue()).isEqualTo("3");
    }

    @Test
    void quotesInFeetAndInThePreferredUnit() throws Exception {
        assertThat(quote("10", ft, 200).get("cost").get("amount").stringValue()).isEqualTo("9.144");
        assertThat(quote("2", "m", 200).get("cost").get("amount").stringValue()).isEqualTo("6");
    }

    @Test
    void aUnitItIsntSoldInIs400() throws Exception {
        assertThat(quote("1", "kg", 400).get("detail").stringValue()).contains("can't be measured in");
        quote("0", cm, 400);
        quote("1", "nope", 400);
    }

    @Test
    void noConversionToThePreferredUnitIs400() throws Exception {
        String yard = unit("yd");
        String other = "WIRE-" + UUID.randomUUID().toString().substring(0, 8);
        UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Wire", "prices": [{"amount": "1", "currency": "GBP"}],
                 "measure": {"preferred": "m", "possible": ["%s"]}}""".formatted(other, yard)), 201);
        JsonNode problem = UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", other)
                .param("amount", "1").param("unit", yard).exchange(), 400);
        assertThat(problem.get("detail").stringValue()).contains("no conversion");
    }

    @Test
    void noPriceThenIs400() throws Exception {
        String other = "WIRE-" + UUID.randomUUID().toString().substring(0, 8);
        UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Wire", "prices": [{"amount": "1", "currency": "GBP",
                  "validFrom": "2030-01-01T00:00:00Z"}], "measure": {"preferred": "m", "possible": []}}"""
                .formatted(other)), 201);
        JsonNode problem = UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", other)
                .param("amount", "1").param("unit", "m").exchange(), 400);
        assertThat(problem.get("detail").stringValue()).contains("no price");
        UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", other).param("amount", "1")
                .param("unit", "m").param("at", "2030-06-01T00:00:00Z").exchange(), 200);
    }

    @Test
    void quotesInTheProductsCurrencyAndRefusesAnother() throws Exception {
        JsonNode pounds = quoteIn("GBP", 200);
        assertThat(pounds.get("cost").get("currency").stringValue()).isEqualTo("GBP");
        assertThat(pounds.get("cost").get("amount").stringValue()).isEqualTo("3");
        JsonNode euros = quoteIn("EUR", 400);
        assertThat(euros.get("detail").stringValue()).contains("priced in GBP").contains("EUR");
        quoteIn("XYZ", 400);
    }

    @Test
    void aCountedProductCantBeQuotedByMeasure() throws Exception {
        String counted = "BOX-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode created = UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Box", "prices": [{"amount": "1", "currency": "GBP"}]}""".formatted(counted)),
                201);
        assertThat(created.get("measure").isNull()).isTrue();
        assertThat(created.get("prices").get(0).get("perUnit").isNull()).isTrue();
        JsonNode problem = UnitApiTest.status(mvc.get().uri("/api/products/{id}/measured-quote", counted)
                .param("amount", "1").param("unit", "m").exchange(), 400);
        assertThat(problem.get("detail").stringValue()).contains("isn't sold by measure");
    }

    @Test
    void anUnknownUnitInTheMeasureIs400AndNothingIsListed() throws Exception {
        String other = "WIRE-" + UUID.randomUUID().toString().substring(0, 8);
        UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Wire", "prices": [{"amount": "1.00", "currency": "GBP"}], "measure": {"preferred": "nope", "possible": []}}"""
                .formatted(other)), 400);
        UnitApiTest.status(mvc.get().uri("/api/products/{id}", other).exchange(), 404);
        UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Wire", "prices": [{"amount": "1.00", "currency": "GBP"}], "measure": {"possible": ["m"]}}""".formatted(other)), 400);
    }

    @Test
    void aMeasureTooLongToStoreIs400AndNothingIsListed() throws Exception {
        String other = "WIRE-" + UUID.randomUUID().toString().substring(0, 8);
        java.util.List<String> symbols = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) { // five added units with 30-character symbols: a 150-character reference
            String symbol = ("L" + i + UUID.randomUUID().toString().replace("-", "")).substring(0, 30);
            UnitApiTest.status(post("/api/units", """
                    {"name": "%s", "symbol": "%s"}""".formatted(symbol, symbol)), 201);
            symbols.add(symbol);
        }
        String huge = String.join("*", symbols);
        UnitApiTest.status(post("/api/products", """
                {"id": "%s", "name": "Wire", "prices": [{"amount": "1.00", "currency": "GBP"}], "measure": {"preferred": "%s", "possible": []}}"""
                .formatted(other, huge)), 400);
        UnitApiTest.status(mvc.get().uri("/api/products/{id}", other).exchange(), 404);
    }
}
