package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LiteralTest {

    @Test
    @DisplayName("extension: a literal needs a value")
    void needsValue() {
        assertThatThrownBy(() -> new NumberLiteral(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("value");
        assertThatThrownBy(() -> new DateLiteral(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("value");
    }

    @Test
    @DisplayName("extension: literals are equal as records, so scale matters for equality")
    void recordEquality() {
        assertThat(new NumberLiteral(new BigDecimal("10"))).isEqualTo(new NumberLiteral(new BigDecimal("10")));
        assertThat(new NumberLiteral(new BigDecimal("10"))).isNotEqualTo(new NumberLiteral(new BigDecimal("10.00")));
    }

    @Test
    @DisplayName("extension: a literal becomes a variable named after its value")
    void asVariable() {
        assertThat(new NumberLiteral(new BigDecimal("10")).asVariable())
                .isEqualTo(new NumberVariable("10", new BigDecimal("10")));
        assertThat(new NumberLiteral(new BigDecimal("1E+1")).asVariable().name()).isEqualTo("10");
        Instant when = Instant.parse("2026-12-04T09:00:00Z");
        assertThat(new DateLiteral(when).asVariable()).isEqualTo(new DateVariable("2026-12-04T09:00:00Z", when));
    }

    @Test
    @DisplayName("extension: a number literal compares by value, so 10 equals 10.00")
    void comparesByValue() {
        Variable ten = new NumberLiteral(new BigDecimal("10")).asVariable();
        assertThat(ten.equalTo(new NumberVariable("x", new BigDecimal("10.00"))).value()).isTrue();
    }
}
