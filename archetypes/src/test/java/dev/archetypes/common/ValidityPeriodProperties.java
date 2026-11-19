package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.LongRange;

class ValidityPeriodProperties {

    @Property
    void containsEveryInstantInside(
            @ForAll @LongRange(min = -10_000_000_000L, max = 10_000_000_000L) long a,
            @ForAll @LongRange(min = -10_000_000_000L, max = 10_000_000_000L) long b,
            @ForAll @LongRange(min = -10_000_000_000L, max = 10_000_000_000L) long c) {
        long[] sorted = {a, b, c};
        Arrays.sort(sorted);
        Assume.that(sorted[1] < sorted[2]);
        Instant lo = Instant.ofEpochSecond(sorted[0]);
        Instant mid = Instant.ofEpochSecond(sorted[1]);
        Instant hi = Instant.ofEpochSecond(sorted[2]);

        ValidityPeriod period = ValidityPeriod.between(lo, hi);

        assertThat(period.contains(mid)).isTrue();
        assertThat(period.contains(hi)).isFalse();
    }
}
