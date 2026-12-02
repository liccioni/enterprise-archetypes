package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.stream.Stream;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

class VariableProperties {

    @Property
    void lessThanMatchesCompareTo(@ForAll BigDecimal a, @ForAll BigDecimal b) {
        NumberVariable lhs = new NumberVariable("a", a);
        NumberVariable rhs = new NumberVariable("b", b);

        assertThat(lhs.lessThan(rhs).value()).isEqualTo(a.compareTo(b) < 0);
        long trueCount = Stream.of(lhs.lessThan(rhs), lhs.equalTo(rhs), lhs.greaterThan(rhs))
                .filter(Proposition::value)
                .count();
        assertThat(trueCount).isEqualTo(1);
    }
}
