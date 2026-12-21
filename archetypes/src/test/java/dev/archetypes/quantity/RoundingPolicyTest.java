package dev.archetypes.quantity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RoundingPolicyTest {

    private static final BigDecimal POSITIVE = new BigDecimal("4.45");
    private static final BigDecimal NEGATIVE = new BigDecimal("-4.45");

    private static void assertRounds(RoundingPolicy policy, String amount, String expected) {
        assertThat(policy.apply(new BigDecimal(amount))).isEqualByComparingTo(expected);
    }

    @Test
    @DisplayName("§10.10.3 numberOfDigits counts places either side of the point")
    void numberOfDigits() {
        assertRounds(RoundingPolicy.round(2, 5), "142.312", "142.31");
        assertRounds(RoundingPolicy.round(1, 5), "142.312", "142.3");
        assertRounds(RoundingPolicy.round(0, 5), "142.312", "142");
        assertRounds(RoundingPolicy.round(-1, 5), "142.312", "140");
        assertRounds(RoundingPolicy.round(-2, 5), "142.312", "100");
        assertThat(RoundingPolicy.round(-1, 5).apply(new BigDecimal("142.312")).toPlainString()).isEqualTo("140");
        assertThat(RoundingPolicy.round(-1, 5).apply(new BigDecimal("142.312")).scale()).isZero();
    }

    @Test
    @DisplayName("§10.10.3 ROUND_UP moves away from zero")
    void roundUp() {
        assertThat(RoundingPolicy.roundUp(1).apply(POSITIVE)).isEqualByComparingTo("4.5");
        assertThat(RoundingPolicy.roundUp(1).apply(NEGATIVE)).isEqualByComparingTo("-4.5");
    }

    @Test
    @DisplayName("§10.10.3 ROUND_DOWN moves towards zero")
    void roundDown() {
        assertThat(RoundingPolicy.roundDown(1).apply(POSITIVE)).isEqualByComparingTo("4.4");
        assertThat(RoundingPolicy.roundDown(1).apply(NEGATIVE)).isEqualByComparingTo("-4.4");
    }

    @Test
    @DisplayName("§10.10.3 ROUND compares the next digit with the rounding digit")
    void round() {
        assertThat(RoundingPolicy.round(1, 5).apply(POSITIVE)).isEqualByComparingTo("4.5");
        assertThat(RoundingPolicy.round(1, 5).apply(NEGATIVE)).isEqualByComparingTo("-4.5");
        assertThat(RoundingPolicy.round(1, 6).apply(POSITIVE)).isEqualByComparingTo("4.4");
        assertThat(RoundingPolicy.round(1, 6).apply(NEGATIVE)).isEqualByComparingTo("-4.4");
    }

    @Test
    @DisplayName("§10.10.3 rounding by step")
    void byStep() {
        BigDecimal quarter = new BigDecimal("0.25");
        assertThat(RoundingPolicy.roundUpByStep(quarter).apply(POSITIVE)).isEqualByComparingTo("4.50");
        assertThat(RoundingPolicy.roundUpByStep(quarter).apply(NEGATIVE)).isEqualByComparingTo("-4.50");
        assertThat(RoundingPolicy.roundDownByStep(quarter).apply(POSITIVE)).isEqualByComparingTo("4.25");
        assertThat(RoundingPolicy.roundDownByStep(quarter).apply(NEGATIVE)).isEqualByComparingTo("-4.25");
        assertRounds(RoundingPolicy.roundUpByStep(new BigDecimal("0.05")), "3.1412", "3.15");
        assertThat(RoundingPolicy.roundUpByStep(quarter).apply(new BigDecimal("4.25"))).isEqualByComparingTo("4.25");
        assertThat(RoundingPolicy.roundUpByStep(quarter).apply(new BigDecimal("-4.25"))).isEqualByComparingTo("-4.25");
    }

    @Test
    @DisplayName("§10.10.3 towards positive and towards negative")
    void towards() {
        assertThat(RoundingPolicy.roundTowardsPositive(1).apply(POSITIVE)).isEqualByComparingTo("4.5");
        assertThat(RoundingPolicy.roundTowardsPositive(1).apply(NEGATIVE)).isEqualByComparingTo("-4.4");
        assertThat(RoundingPolicy.roundTowardsNegative(1).apply(POSITIVE)).isEqualByComparingTo("4.4");
        assertThat(RoundingPolicy.roundTowardsNegative(1).apply(NEGATIVE)).isEqualByComparingTo("-4.5");
    }

    @Test
    @DisplayName("§10.10.3 the VAT example: 17.5% of £1 rounds to 18p")
    void vatExample() {
        BigDecimal vat = BigDecimal.ONE.multiply(new BigDecimal("0.175"));
        assertThat(RoundingPolicy.round(2, 5).apply(vat)).isEqualByComparingTo("0.18");
    }

    @Test
    void policiesNeedTheirAttributes() {
        assertThatThrownBy(() -> new RoundingPolicy(RoundingStrategy.ROUND_UP, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RoundingPolicy(RoundingStrategy.ROUND, 2, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RoundingPolicy(RoundingStrategy.ROUND_UP_BY_STEP, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundingPolicy.roundUpByStep(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundingPolicy.roundDownByStep(new BigDecimal("-0.25")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundingPolicy.round(2, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundingPolicy.round(2, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RoundingPolicy(null, 2, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("strategy");
    }
}
