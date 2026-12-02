package dev.archetypes.quantity;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class UnitProperties {

    @Property
    void dividingByWhatWasMultipliedGivesTheUnitBack(@ForAll("siUnits") Unit a, @ForAll("siUnits") Unit b) {
        assertThat(a.times(b).per(b)).isEqualTo(a);
    }

    @Property
    void multiplyingCommutes(@ForAll("siUnits") Unit a, @ForAll("siUnits") Unit b) {
        assertThat(a.times(b)).isEqualTo(b.times(a));
    }

    @Provide
    Arbitrary<Unit> siUnits() {
        Arbitrary<Unit> base = Arbitraries.of(
                Units.METER, Units.KILOGRAM, Units.SECOND, Units.AMPERE, Units.KELVIN, Units.MOLE, Units.CANDELA);
        return Arbitraries.oneOf(base, base.flatMap(x -> base.map(y -> x.per(y))));
    }
}
