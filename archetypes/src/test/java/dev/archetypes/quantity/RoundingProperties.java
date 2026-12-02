package dev.archetypes.quantity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

class RoundingProperties {

    @Provide
    Arbitrary<BigDecimal> amounts() {
        return Arbitraries.bigDecimals().between(new BigDecimal("-100000"), new BigDecimal("100000")).ofScale(6);
    }

    private static BigDecimal unit(int digits) {
        return BigDecimal.ONE.movePointLeft(digits);
    }

    @Property
    void resultHasAtMostTheRequestedDigitsAndStaysClose(
            @ForAll("amounts") BigDecimal x, @ForAll @IntRange(min = 0, max = 4) int digits) {
        for (RoundingPolicy policy : new RoundingPolicy[] {
            RoundingPolicy.roundUp(digits), RoundingPolicy.roundDown(digits), RoundingPolicy.round(digits, 5),
            RoundingPolicy.roundTowardsPositive(digits), RoundingPolicy.roundTowardsNegative(digits)
        }) {
            BigDecimal r = policy.apply(x);
            assertThat(r.scale()).isLessThanOrEqualTo(digits);
            assertThat(r.subtract(x).abs()).isLessThan(unit(digits));
            assertThat(policy.apply(r)).isEqualByComparingTo(r);
        }
    }

    @Property
    void directionsHold(@ForAll("amounts") BigDecimal x, @ForAll @IntRange(min = 0, max = 4) int digits) {
        assertThat(RoundingPolicy.roundUp(digits).apply(x).abs()).isGreaterThanOrEqualTo(x.abs());
        assertThat(RoundingPolicy.roundDown(digits).apply(x).abs()).isLessThanOrEqualTo(x.abs());
        assertThat(RoundingPolicy.roundTowardsPositive(digits).apply(x)).isGreaterThanOrEqualTo(x);
        assertThat(RoundingPolicy.roundTowardsNegative(digits).apply(x)).isLessThanOrEqualTo(x);
    }

    @Property
    void roundWithDigitFiveIsHalfUp(@ForAll("amounts") BigDecimal x, @ForAll @IntRange(min = 0, max = 4) int digits) {
        assertThat(RoundingPolicy.round(digits, 5).apply(x)).isEqualByComparingTo(x.setScale(digits, RoundingMode.HALF_UP));
    }
}
