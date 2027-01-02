package dev.archetypes.example.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder;
import tools.jackson.databind.JsonNode;

/** The seven rounding strategies (Phase 18b, §11.7.3) on the same number and its negative. */
@SpringBootTest
@AutoConfigureMockMvc
class RoundingApiTest {

    @Autowired
    MockMvcTester mvc;

    @ParameterizedTest(name = "{1} rounds {0} to {5}")
    @CsvSource({
        "31.725, ROUND_UP, 2, , , 31.73",
        "-31.725, ROUND_UP, 2, , , -31.73",
        "31.725, ROUND_DOWN, 2, , , 31.72",
        "-31.725, ROUND_DOWN, 2, , , -31.72",
        "31.725, ROUND, 2, 5, , 31.73",
        "-31.725, ROUND, 2, 5, , -31.73",
        "31.724, ROUND, 2, 5, , 31.72",
        "-31.724, ROUND, 2, 5, , -31.72",
        "31.725, ROUND_UP_BY_STEP, , , 0.05, 31.75",
        "-31.725, ROUND_UP_BY_STEP, , , 0.05, -31.75",
        "31.725, ROUND_DOWN_BY_STEP, , , 0.05, 31.7",
        "-31.725, ROUND_DOWN_BY_STEP, , , 0.05, -31.7",
        "31.725, ROUND_TOWARDS_POSITIVE, 2, , , 31.73",
        "-31.725, ROUND_TOWARDS_POSITIVE, 2, , , -31.72",
        "31.725, ROUND_TOWARDS_NEGATIVE, 2, , , 31.72",
        "-31.725, ROUND_TOWARDS_NEGATIVE, 2, , , -31.73",
    })
    void roundsWithEachStrategy(String amount, String strategy, String digits, String roundingDigit, String step,
            String rounded) throws Exception {
        MockMvcRequestBuilder request = mvc.get().uri("/api/rounding").param("amount", amount)
                .param("strategy", strategy);
        if (digits != null) {
            request = request.param("digits", digits);
        }
        if (roundingDigit != null) {
            request = request.param("roundingDigit", roundingDigit);
        }
        if (step != null) {
            request = request.param("step", step);
        }
        JsonNode result = UnitApiTest.status(request.exchange(), 200);
        assertThat(result.get("rounded").stringValue()).isEqualTo(rounded);
        assertThat(result.get("amount").stringValue()).isEqualTo(amount);
        assertThat(result.get("strategy").stringValue()).isEqualTo(strategy);
    }

    @Test
    void aStrategyWithoutWhatItNeedsIs400() throws Exception {
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1").param("strategy", "ROUND_UP_BY_STEP")
                .exchange(), 400);
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1").param("strategy", "ROUND_UP")
                .exchange(), 400);
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1").param("strategy", "ROUND")
                .param("digits", "2").exchange(), 400);
    }

    @Test
    void anUnknownStrategyIs400() throws Exception {
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1").param("strategy", "BANKERS")
                .param("digits", "2").exchange(), 400);
    }

    @ParameterizedTest(name = "{0}={1} is refused before rounding")
    @CsvSource({
        "digits, 1000000000",
        "digits, -2147483648",
        "step, 1E-1000000000",
        "step, 1E+1000000000",
    })
    void anOutsizedDigitsOrStepIs400(String name, String value) throws Exception {
        String strategy = name.equals("step") ? "ROUND_UP_BY_STEP" : "ROUND_UP";
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1").param("strategy", strategy)
                .param(name, value).exchange(), 400);
    }

    @Test
    void anOutsizedAmountIs400Everywhere() throws Exception {
        UnitApiTest.status(mvc.get().uri("/api/rounding").param("amount", "1E+999999999").param("strategy", "ROUND_UP")
                .param("digits", "2").exchange(), 400);
        UnitApiTest.status(mvc.get().uri("/api/quantities/convert").param("amount", "1E+999999999").param("from", "m")
                .param("to", "m").exchange(), 400);
        UnitApiTest.status(mvc.get().uri("/api/cost-per-unit").param("amount", "1").param("currency", "GBP")
                .param("quantity", "1E-999999999").param("unit", "kg").exchange(), 400);
    }
}
