package dev.archetypes.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class MoneyProperties {

    @Provide
    Arbitrary<Money> pounds() {
        return Arbitraries.bigDecimals().between(new BigDecimal("-1000000"), new BigDecimal("1000000")).ofScale(4)
                .map(amount -> new Money(amount, MoneyTest.GBP));
    }

    @Provide
    Arbitrary<Money> positivePounds() {
        return Arbitraries.bigDecimals().between(new BigDecimal("0.0001"), new BigDecimal("1000000")).ofScale(4)
                .map(amount -> new Money(amount, MoneyTest.GBP));
    }

    @Property
    void addingThenSubtractingGivesTheOriginal(@ForAll("pounds") Money a, @ForAll("pounds") Money b) {
        assertThat(a.add(b).subtract(b)).isEqualTo(a);
    }

    @Property
    void addingCommutes(@ForAll("pounds") Money a, @ForAll("pounds") Money b) {
        assertThat(a.add(b)).isEqualTo(b.add(a));
    }

    @Property
    void addingAPositiveAmountIncreases(@ForAll("pounds") Money a, @ForAll("positivePounds") Money b) {
        assertThat(a.add(b).greaterThan(a)).isTrue();
    }
}
