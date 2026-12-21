package dev.archetypes.money;

import static dev.archetypes.money.MoneyTest.gbp;
import static dev.archetypes.quantity.Units.KILOGRAM;
import static dev.archetypes.quantity.Units.METER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.quantity.Unit;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CostPerUnitTest {

    static Quantity q(String amount, Unit unit) {
        return new Quantity(new BigDecimal(amount), unit);
    }

    @Test
    @DisplayName("Table 11.5 money divided by a quantity is a cost per unit")
    void divideByQuantity() {
        CostPerUnit perKilo = gbp("10").divide(q("4", KILOGRAM));

        assertThat(perKilo).isEqualTo(new CostPerUnit(gbp("2.50"), KILOGRAM));
        assertThat(perKilo.costOf(q("3", KILOGRAM))).isEqualTo(gbp("7.50"));
    }

    @Test
    @DisplayName("Table 11.5 dividing by a derived unit keeps the unit")
    void derivedUnit() {
        Unit squareMeter = METER.times(METER);
        assertThat(gbp("30").divide(q("12", squareMeter))).isEqualTo(new CostPerUnit(gbp("2.5"), squareMeter));
    }

    @Test
    @DisplayName("Table 11.5 dividing by a zero quantity is an error")
    void zeroQuantity() {
        assertThatThrownBy(() -> gbp("10").divide(q("0", KILOGRAM))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("Table 11.5 a cost per kilo can't price metres")
    void wrongUnit() {
        CostPerUnit perKilo = new CostPerUnit(gbp("2.50"), KILOGRAM);
        assertThatThrownBy(() -> perKilo.costOf(q("3", METER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Table 11.5 a cost per kg can't price a quantity in m");
        CostPerUnit perManHour = new CostPerUnit(gbp("18.37"), Units.MAN_HOUR);
        assertThatThrownBy(() -> perManHour.costOf(q("3", KILOGRAM)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Table 11.5 a cost per man-hour can't price a quantity in kg");
    }

    @Test
    @DisplayName("Table 11.5 a cost per unit needs a cost and a unit")
    void needsFields() {
        assertThatThrownBy(() -> new CostPerUnit(null, KILOGRAM))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("cost");
        assertThatThrownBy(() -> new CostPerUnit(gbp("1"), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("unit");
        assertThatThrownBy(() -> new CostPerUnit(gbp("1"), KILOGRAM).costOf(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("Table 11.5 costs compare by value, so £2.50 per kg equals £2.500 per kg")
    void equalityByValue() {
        assertThat(new CostPerUnit(gbp("2.50"), KILOGRAM)).isEqualTo(new CostPerUnit(gbp("2.500"), KILOGRAM))
                .hasSameHashCodeAs(new CostPerUnit(gbp("2.500"), KILOGRAM));
        assertThat(new CostPerUnit(gbp("2.50"), KILOGRAM)).isNotEqualTo(new CostPerUnit(gbp("2.50"), METER));
    }

    @Test
    @DisplayName("§11.7.3 a cost per unit rounds as money does")
    void rounds() {
        CostPerUnit third = gbp("10").divide(q("3", KILOGRAM));
        assertThat(third.round(RoundingPolicy.round(2, 5))).isEqualTo(new CostPerUnit(gbp("3.33"), KILOGRAM));
    }
}
