package dev.archetypes.quantity;

import static dev.archetypes.quantity.Units.METER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UnitConverterTest {

    private static final BaseUnit INCH = new BaseUnit("inch", "in", "an imperial length", null);
    private static final StandardConversion INCH_TO_METER =
            new StandardConversion(INCH, METER, new BigDecimal("0.0254"));

    @Test
    @DisplayName("§10.11 converting multiplies by the conversion factor")
    void convert() {
        UnitConverter converter = new UnitConverter(List.of(INCH_TO_METER));
        assertThat(converter.convert(new Quantity(BigDecimal.TEN, INCH), METER))
                .isEqualTo(new Quantity(new BigDecimal("0.254"), METER));
    }

    @Test
    @DisplayName("§10.11 a missing conversion is refused")
    void missingConversion() {
        UnitConverter converter = new UnitConverter(List.of(INCH_TO_METER));
        assertThatThrownBy(() -> converter.convert(new Quantity(BigDecimal.ONE, METER), INCH))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("meter")
                .hasMessageContaining("inch");
        BaseUnit foot = new BaseUnit("foot", "ft", "an imperial length", null);
        assertThatThrownBy(() -> converter.convert(new Quantity(BigDecimal.ONE, INCH), foot))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("no conversion from inch to foot");
    }

    @Test
    @DisplayName("§10.11 converting to the same unit changes nothing")
    void sameUnit() {
        Quantity tenMeters = new Quantity(BigDecimal.TEN, METER);
        assertThat(new UnitConverter(List.of(INCH_TO_METER)).convert(tenMeters, METER)).isEqualTo(tenMeters);
    }

    @Test
    void malformedConversionsAreRefused() {
        assertThatThrownBy(() -> new StandardConversion(INCH, METER, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StandardConversion(METER, METER, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StandardConversion(null, METER, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("source");
        assertThatThrownBy(() -> new UnitConverter(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UnitConverter(
                        List.of(INCH_TO_METER, new StandardConversion(INCH, METER, new BigDecimal("0.025")))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
