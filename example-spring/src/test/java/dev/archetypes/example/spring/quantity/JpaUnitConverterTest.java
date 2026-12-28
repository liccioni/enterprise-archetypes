package dev.archetypes.example.spring.quantity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Stored standard conversions (Phase 18b, §10.6), used through the library's unit converter. Each test adds units of
 * its own, so tests sharing the context's database don't clash over a pair.
 */
@SpringBootTest
class JpaUnitConverterTest {

    @Autowired
    JpaUnitConverter conversions;

    @Autowired
    UnitRegistry units;

    private BaseUnit fresh() {
        String symbol = "c" + UUID.randomUUID().toString().substring(0, 6);
        return units.add("unit " + symbol, symbol, null);
    }

    @Test
    void storesAndUsesAConversion() {
        BaseUnit cm = fresh();
        conversions.add(cm, Units.METER, new BigDecimal("0.01"));
        assertThat(conversions.convert(new Quantity(new BigDecimal("250"), cm), Units.METER).amount())
                .isEqualByComparingTo("2.5");
        assertThat(conversions.conversions()).anySatisfy(c -> {
            assertThat(c.source()).isEqualTo(cm);
            assertThat(c.conversionFactor()).isEqualByComparingTo("0.01");
        });
        assertThat(conversions.converter().convert(new Quantity(BigDecimal.ONE, cm), Units.METER).amount())
                .isEqualByComparingTo("0.01");
    }

    @Test
    void refusesASecondConversionForAPair() {
        BaseUnit unit = fresh();
        conversions.add(unit, Units.METER, BigDecimal.TEN);
        assertThatThrownBy(() -> conversions.add(unit, Units.METER, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("two conversions");
    }

    @Test
    void refusesNonPositiveOrSameUnitOrUnholdableFactors() {
        BaseUnit unit = fresh();
        assertThatThrownBy(() -> conversions.add(unit, Units.METER, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> conversions.add(unit, unit, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> conversions.add(unit, Units.METER, new BigDecimal("0.0000000001")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at most");
        assertThatThrownBy(() -> conversions.add(unit, Units.METER, new BigDecimal("12345678901")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at most");
    }

    @Test
    void convertsDerivedUnits() {
        BaseUnit unit = fresh();
        var square = units.unit(unit.symbol() + "^2");
        conversions.add(units.unit("m^2"), square, new BigDecimal("10000"));
        assertThat(conversions.convert(new Quantity(new BigDecimal("1.5"), units.unit("m^2")), square).amount())
                .isEqualByComparingTo("15000");
    }

    @Test
    void aQuantityAlreadyInTheUnitIsItself() {
        Quantity five = new Quantity(BigDecimal.valueOf(5), Units.KELVIN);
        assertThat(conversions.convert(five, Units.KELVIN)).isSameAs(five);
    }

    @Test
    void noConversionThrowsNoSuchElement() {
        BaseUnit unit = fresh();
        assertThatThrownBy(() -> conversions.convert(new Quantity(BigDecimal.ONE, unit), Units.METER))
                .isInstanceOf(NoSuchElementException.class);
    }
}
