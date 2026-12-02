package dev.archetypes.quantity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class QuantityProperties {

    @Provide
    Arbitrary<Quantity> meters() {
        return Arbitraries.bigDecimals().between(new BigDecimal("-1000000"), new BigDecimal("1000000")).ofScale(6)
                .map(amount -> new Quantity(amount, Units.METER));
    }

    @Provide
    Arbitrary<BigDecimal> factors() {
        return Arbitraries.bigDecimals().between(new BigDecimal("-1000"), new BigDecimal("1000")).ofScale(3);
    }

    @Property
    void addingThenSubtractingGivesTheOriginal(@ForAll("meters") Quantity a, @ForAll("meters") Quantity b) {
        assertThat(a.add(b).subtract(b)).isEqualTo(a);
    }

    @Property
    void addingCommutes(@ForAll("meters") Quantity a, @ForAll("meters") Quantity b) {
        assertThat(a.add(b)).isEqualTo(b.add(a));
    }

    @Property
    void multiplyingThenDividingGivesTheOriginal(@ForAll("meters") Quantity a, @ForAll("factors") BigDecimal k) {
        Assume.that(k.signum() != 0);
        assertThat(a.multiply(k).divide(k)).isEqualTo(a);
    }
}
