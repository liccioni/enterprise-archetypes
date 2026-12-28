package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.spring.quantity.JpaUnitConverter;
import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * With the demo on, there are units to show (Phase 18b): centimetre and foot, conversions to and from the metre, and
 * speaker cable sold by the metre. Its own context, as in {@link InventoryRunnerTest}.
 */
@SpringBootTest(properties = {WidgetSaleRunner.ENABLED + "=true", "spring.application.name=units-runner-test"})
@AutoConfigureMockMvc
class UnitsRunnerTest {

    @Autowired
    UnitRegistry units;

    @Autowired
    JpaUnitConverter conversions;

    @Autowired
    MockMvcTester mvc;

    private String in(String amount, String from, String to) {
        return conversions.convert(new Quantity(new BigDecimal(amount), units.unit(from)), units.unit(to)).amount()
                .stripTrailingZeros().toPlainString();
    }

    @Test
    void unitsAndCableForTheDemo() {
        assertThat(units.unit("cm").name()).isEqualTo("centimetre");
        assertThat(units.unit("ft").name()).isEqualTo("foot");
        assertThat(in("250", "cm", "m")).isEqualTo("2.5");
        assertThat(in("2", "m", "cm")).isEqualTo("200");
        assertThat(in("10", "ft", "m")).isEqualTo("3.048");
        assertThat(units.unit("m")).isEqualTo(Units.METER);
        assertThat(mvc.get().uri("/api/products/CABLE-1")).hasStatusOk().bodyJson()
                .extractingPath("$.measure.possible[*].symbol").isEqualTo(java.util.List.of("cm", "ft"));
        assertThat(mvc.get().uri("/api/products/CABLE-1/measured-quote").param("amount", "250").param("unit", "cm"))
                .hasStatusOk().bodyJson().extractingPath("$.cost.amount").isEqualTo("7.5");
        assertThat(mvc.get().uri("/api/products/CABLE-1")).hasStatusOk().bodyJson()
                .extractingPath("$.name").isEqualTo("Speaker cable");
    }
}
