package dev.archetypes.quantity;

import static dev.archetypes.quantity.Units.KILOGRAM;
import static dev.archetypes.quantity.Units.METER;
import static dev.archetypes.quantity.Units.ONE;
import static dev.archetypes.quantity.Units.SECOND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuantityTest {

    private static Quantity q(String amount, Unit unit) {
        return new Quantity(new BigDecimal(amount), unit);
    }

    @Test
    @DisplayName("§10.10.1 adding and subtracting need the same metric")
    void addAndSubtract() {
        assertThat(q("2", METER).add(q("3", METER))).isEqualTo(q("5", METER));
        assertThat(q("2", METER).subtract(q("3", METER))).isEqualTo(q("-1", METER));
        assertThatThrownBy(() -> q("2", METER).add(q("3", SECOND)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§10.10.1");
        assertThatThrownBy(() -> q("2", METER).subtract(q("3", SECOND)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§10.10.1");
    }

    @Test
    @DisplayName("§10.10.1 operations leave both operands unchanged")
    void operandsUnchanged() {
        Quantity two = q("2", METER);
        Quantity three = q("3", METER);
        two.add(three);
        two.multiply(three);
        assertThat(two.amount()).isEqualByComparingTo("2");
        assertThat(three.amount()).isEqualByComparingTo("3");
        assertThat(two.metric()).isEqualTo(METER);
    }

    @Test
    @DisplayName("§10.10.1 multiplying and dividing quantities combines their units")
    void multiplyAndDivideQuantities() {
        assertThat(q("2", METER).multiply(q("3", METER))).isEqualTo(q("6", METER.times(METER)));
        assertThat(q("10", METER).divide(q("4", SECOND))).isEqualTo(q("2.5", METER.per(SECOND)));
        assertThat(q("10", METER).divide(q("4", SECOND)).metric().symbol()).isEqualTo("m·s^-1");
    }

    @Test
    @DisplayName("§10.10.1 multiplying and dividing by a number keeps the metric")
    void scaleByNumber() {
        assertThat(q("2", KILOGRAM).multiply(new BigDecimal("1.5"))).isEqualTo(q("3", KILOGRAM));
        assertThat(q("3", KILOGRAM).divide(new BigDecimal("2"))).isEqualTo(q("1.5", KILOGRAM));
    }

    @Test
    @DisplayName("§10.10.1 a quotient in cancelling units is dimensionless")
    void cancellingUnits() {
        assertThat(q("6", METER).divide(q("2", METER))).isEqualTo(q("3", ONE));
        Quantity length = q("2", METER).multiply(q("3", SECOND)).divide(q("3", SECOND));
        assertThat(length).isEqualTo(q("2", METER));
        assertThat(length.add(q("1", METER))).isEqualTo(q("3", METER));
    }

    @Test
    @DisplayName("§10.10.3 division keeps high precision")
    void divisionPrecision() {
        Quantity third = q("1", METER).divide(new BigDecimal("3"));
        assertThat(third.amount().precision()).isEqualTo(34);
        assertThat(q("1", METER).divide(q("3", ONE)).amount().precision()).isEqualTo(34);
        assertThatThrownBy(() -> q("1", METER).divide(BigDecimal.ZERO)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> q("1", METER).divide(q("0", SECOND))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("§10.10.2 comparisons need the same metric")
    void comparisons() {
        assertThat(q("2", KILOGRAM).greaterThan(q("1", KILOGRAM))).isTrue();
        assertThat(q("1", KILOGRAM).greaterThan(q("1", KILOGRAM))).isFalse();
        assertThat(q("1", KILOGRAM).lessThan(q("2", KILOGRAM))).isTrue();
        assertThat(q("1", KILOGRAM).lessThan(q("1", KILOGRAM))).isFalse();
        assertThat(q("1", KILOGRAM).equalTo(q("1", KILOGRAM))).isTrue();
        assertThat(q("1", KILOGRAM).equalTo(q("2", KILOGRAM))).isFalse();
        assertThatThrownBy(() -> q("1", KILOGRAM).equalTo(q("1", METER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§10.10.2");
        assertThatThrownBy(() -> q("1", KILOGRAM).greaterThan(q("1", METER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> q("1", KILOGRAM).lessThan(q("1", METER))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§10.10.2 amounts compare by value, whatever their scale")
    void valueEquality() {
        assertThat(q("1.0", METER).equalTo(q("1.00", METER))).isTrue();
        assertThat(q("1.0", METER)).isEqualTo(q("1.00", METER));
        assertThat(q("1.0", METER)).hasSameHashCodeAs(q("1.00", METER));
        assertThat(q("0.00", METER)).hasSameHashCodeAs(q("0", METER));
        assertThat(q("1", METER)).isNotEqualTo(q("1", SECOND));
        assertThat(q("1", METER)).isNotEqualTo(q("2", METER)).isNotEqualTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("§10.10.3 rounding returns a new quantity in the same metric")
    void rounding() {
        Quantity rounded = q("142.312", METER).round(RoundingPolicy.round(1, 5));
        assertThat(rounded).isEqualTo(q("142.3", METER));
    }

    @Test
    void amountAndMetricAreMandatory() {
        assertThatThrownBy(() -> new Quantity(null, METER))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("amount");
        assertThatThrownBy(() -> new Quantity(BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("metric");
    }
}
