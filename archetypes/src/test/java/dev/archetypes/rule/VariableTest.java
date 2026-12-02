package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VariableTest {

    private static NumberVariable number(String name, String value) {
        return new NumberVariable(name, new BigDecimal(value));
    }

    @Test
    @DisplayName("§12.14 a variable compares with another to give a proposition")
    void comparesNumbers() {
        NumberVariable weight = number("baggageWeight", "7");
        NumberVariable allowance = number("baggageAllowance", "8");

        Proposition result = weight.lessThanOrEqualTo(allowance);
        assertThat(result.value()).isTrue();
        assertThat(result.name()).isEqualTo("(baggageWeight LESS_THAN_OR_EQUAL_TO baggageAllowance)");
        assertThat(weight.greaterThan(allowance).value()).isFalse();
    }

    @Test
    @DisplayName("§12.14 each quantifier against an equal, a lower and a higher value")
    void allSixQuantifiers() {
        NumberVariable five = number("x", "5");
        NumberVariable equal = number("equal", "5");
        NumberVariable lower = number("lower", "4");
        NumberVariable higher = number("higher", "6");

        assertThat(five.equalTo(equal).value()).isTrue();
        assertThat(five.equalTo(lower).value()).isFalse();
        assertThat(five.equalTo(higher).value()).isFalse();

        assertThat(five.notEqualTo(equal).value()).isFalse();
        assertThat(five.notEqualTo(lower).value()).isTrue();
        assertThat(five.notEqualTo(higher).value()).isTrue();

        assertThat(five.greaterThan(equal).value()).isFalse();
        assertThat(five.greaterThan(lower).value()).isTrue();
        assertThat(five.greaterThan(higher).value()).isFalse();

        assertThat(five.lessThan(equal).value()).isFalse();
        assertThat(five.lessThan(lower).value()).isFalse();
        assertThat(five.lessThan(higher).value()).isTrue();

        assertThat(five.greaterThanOrEqualTo(equal).value()).isTrue();
        assertThat(five.greaterThanOrEqualTo(lower).value()).isTrue();
        assertThat(five.greaterThanOrEqualTo(higher).value()).isFalse();

        assertThat(five.lessThanOrEqualTo(equal).value()).isTrue();
        assertThat(five.lessThanOrEqualTo(lower).value()).isFalse();
        assertThat(five.lessThanOrEqualTo(higher).value()).isTrue();
    }

    @Test
    @DisplayName("§12.14 a date variable compares dates")
    void comparesDates() {
        DateVariable departure = new DateVariable("departure", Instant.parse("2026-12-01T09:00:00Z"));
        DateVariable deadline = new DateVariable("deadline", Instant.parse("2026-12-24T00:00:00Z"));

        assertThat(departure.lessThan(deadline).value()).isTrue();
        assertThat(departure.compare(Operator.GREATER_THAN_OR_EQUAL_TO, deadline).value()).isFalse();
    }

    @Test
    @DisplayName("§12.14 only like variables compare")
    void rejectsMixedKinds() {
        NumberVariable age = number("age", "30");
        DateVariable today = new DateVariable("today", Instant.EPOCH);

        assertThatThrownBy(() -> age.lessThan(today))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("age")
                .hasMessageContaining("today");
        assertThatThrownBy(() -> today.equalTo(age)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§12.14 a variable compares only with a quantifier")
    void rejectsBooleanOperator() {
        assertThatThrownBy(() -> number("a", "1").compare(Operator.AND, number("b", "2")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("AND");
    }

    @Test
    @DisplayName("§12.14 numbers compare by value whatever their scale")
    void ignoresScale() {
        assertThat(number("a", "18").equalTo(number("b", "18.00")).value()).isTrue();
        assertThat(number("a", "18").notEqualTo(number("b", "18.00")).value()).isFalse();
    }

    @Test
    @DisplayName("§12.14 a variable has a name and a value")
    void requiresNameAndValue() {
        assertThatThrownBy(() -> new NumberVariable("a", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("value");
        assertThatThrownBy(() -> new DateVariable("a", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("value");
        assertThatThrownBy(() -> new NumberVariable(" ", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> number("a", "1").compare(null, number("b", "2")))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> number("a", "1").equalTo(null)).isInstanceOf(NullPointerException.class);
    }
}
