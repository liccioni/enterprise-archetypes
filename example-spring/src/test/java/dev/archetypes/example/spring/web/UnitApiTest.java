package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Units, derived units, conversions and converting a quantity over the API (Phase 18b, ch 10). */
@SpringBootTest
@AutoConfigureMockMvc
class UnitApiTest {

    static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    MvcTestResult post(String path, String json) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    static JsonNode status(MvcTestResult result, int expected) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(expected);
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    String unit() throws Exception {
        String symbol = "u" + UUID.randomUUID().toString().substring(0, 6);
        status(post("/api/units", "{\"name\": \"unit %1$s\", \"symbol\": \"%1$s\", \"definition\": \"a test unit\"}"
                .formatted(symbol)), 201);
        return symbol;
    }

    @Test
    void listsUnits() throws Exception {
        JsonNode units = status(mvc.get().uri("/api/units").exchange(), 200);
        JsonNode meter = units.get(0);
        assertThat(meter.get("symbol").stringValue()).isEqualTo("m");
        assertThat(meter.get("name").stringValue()).isEqualTo("meter");
        assertThat(meter.get("system").stringValue()).isEqualTo("SI");
        assertThat(units.valueStream().map(u -> u.get("symbol").stringValue())).contains("man-hour", "1");
    }

    @Test
    void addsAUnit() throws Exception {
        String symbol = unit();
        JsonNode units = status(mvc.get().uri("/api/units").exchange(), 200);
        assertThat(units.valueStream().filter(u -> u.get("symbol").stringValue().equals(symbol))).singleElement()
                .satisfies(u -> {
                    assertThat(u.get("definition").stringValue()).isEqualTo("a test unit");
                    assertThat(u.get("system").isNull()).isTrue();
                });
        status(post("/api/units", "{\"name\": \"again\", \"symbol\": \"%s\"}".formatted(symbol)), 409);
        status(post("/api/units", "{\"name\": \"metre\", \"symbol\": \"m\"}"), 409);
        status(post("/api/units", "{\"symbol\": \"zz9\"}"), 400);
        status(post("/api/units", "{\"name\": \"bad\", \"symbol\": \"a b\"}"), 400);
    }

    @Test
    void describesADerivedUnit() throws Exception {
        JsonNode newton = status(mvc.get().uri("/api/units/describe").param("unit", "kg m/s^2").exchange(), 200);
        assertThat(newton.get("symbol").stringValue()).isEqualTo("kg*m*s^-2");
        assertThat(newton.get("name").stringValue()).isEqualTo("kilogram·meter·second^-2");
        assertThat(newton.get("display").stringValue()).isEqualTo("kg·m·s^-2");
        assertThat(newton.get("system").stringValue()).isEqualTo("SI");
    }

    @Test
    void aMalformedReferenceIs400() throws Exception {
        JsonNode problem = status(mvc.get().uri("/api/units/describe").param("unit", "m^0").exchange(), 400);
        assertThat(problem.get("detail").stringValue()).contains("m^0");
        status(mvc.get().uri("/api/units/describe").param("unit", "nope").exchange(), 400);
    }

    @Test
    void addsAndListsConversions() throws Exception {
        String symbol = unit();
        JsonNode added = status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"m\", \"factor\": \"0.01\"}".formatted(symbol)), 201);
        assertThat(added.get("factor").stringValue()).isEqualTo("0.01");
        assertThat(added.get("source").get("symbol").stringValue()).isEqualTo(symbol);
        JsonNode all = status(mvc.get().uri("/api/unit-conversions").exchange(), 200);
        assertThat(all.valueStream().filter(c -> c.get("source").get("symbol").stringValue().equals(symbol)))
                .singleElement().satisfies(c -> assertThat(c.get("target").get("name").stringValue()).isEqualTo("meter"));
        status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"m\", \"factor\": \"2\"}".formatted(symbol)), 409);
        status(post("/api/unit-conversions", "{\"source\": \"m\", \"target\": \"m\", \"factor\": \"2\"}"), 400);
        status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"s\", \"factor\": \"0\"}".formatted(symbol)), 400);
        status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"s\", \"factor\": \"0.0000000001\"}".formatted(symbol)), 400);
        status(post("/api/unit-conversions", "{\"source\": \"m\", \"target\": \"s\"}"), 400);
        status(mvc.get().uri("/api/unit-conversions").exchange(), 200);
    }

    @Test
    void convertsAQuantity() throws Exception {
        String symbol = unit();
        status(post("/api/unit-conversions",
                "{\"source\": \"%s\", \"target\": \"m\", \"factor\": \"0.01\"}".formatted(symbol)), 201);
        JsonNode result = status(mvc.get().uri("/api/quantities/convert").param("amount", "250").param("from", symbol)
                .param("to", "m").exchange(), 200);
        assertThat(result.get("quantity").get("amount").stringValue()).isEqualTo("250");
        assertThat(result.get("quantity").get("unit").stringValue()).isEqualTo(symbol);
        assertThat(result.get("converted").get("amount").stringValue()).isEqualTo("2.5");
        assertThat(result.get("converted").get("unit").stringValue()).isEqualTo("m");
        assertThat(result.get("factor").stringValue()).isEqualTo("0.01");
    }

    @Test
    void noConversionIs404() throws Exception {
        String symbol = unit();
        JsonNode problem = status(mvc.get().uri("/api/quantities/convert").param("amount", "1").param("from", symbol)
                .param("to", "m").exchange(), 404);
        assertThat(problem.get("detail").stringValue()).contains("no conversion");
        status(mvc.get().uri("/api/quantities/convert").param("amount", "1").param("from", "nope").param("to", "m")
                .exchange(), 400);
    }
}
