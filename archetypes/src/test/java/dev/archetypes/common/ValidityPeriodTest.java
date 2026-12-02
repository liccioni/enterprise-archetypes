package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ValidityPeriodTest {

    private static final Instant T1 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-06-01T00:00:00Z");

    @Test
    @DisplayName("§4.7 validity can't end before it starts")
    void rejectsReversedPeriod() {
        assertThatThrownBy(() -> ValidityPeriod.between(T2, T1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void alwaysContainsAnything() {
        assertThat(ValidityPeriod.ALWAYS.contains(T1)).isTrue();
        assertThat(ValidityPeriod.ALWAYS.contains(Instant.MIN)).isTrue();
    }

    @Test
    void startIsInclusive() {
        assertThat(ValidityPeriod.between(T1, T2).contains(T1)).isTrue();
    }

    @Test
    void endIsExclusive() {
        assertThat(ValidityPeriod.between(T1, T2).contains(T2)).isFalse();
    }

    @Test
    void openEndedPeriodHasNoEnd() {
        ValidityPeriod fromT1 = ValidityPeriod.from(T1);
        assertThat(fromT1.validTo()).isNull();
        assertThat(fromT1.contains(T1.minusSeconds(1))).isFalse();
        assertThat(fromT1.contains(Instant.MAX)).isTrue();
    }

    @Test
    void containsRejectsNull() {
        assertThatThrownBy(() -> ValidityPeriod.ALWAYS.contains(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void overlapsTreatsTheEndAsExclusiveAndOpenEndsAsForever() {
        Instant t3 = Instant.parse("2026-12-01T00:00:00Z");
        assertThat(ValidityPeriod.between(T1, T2).overlaps(ValidityPeriod.between(T2, t3))).isFalse();
        assertThat(ValidityPeriod.between(T2, t3).overlaps(ValidityPeriod.between(T1, T2))).isFalse();
        assertThat(ValidityPeriod.ALWAYS.overlaps(ValidityPeriod.between(T1, T2))).isTrue();
        assertThat(ValidityPeriod.from(T2).overlaps(ValidityPeriod.between(T1, t3))).isTrue();
        assertThat(ValidityPeriod.from(t3).overlaps(ValidityPeriod.between(T1, T2))).isFalse();
        assertThat(new ValidityPeriod(null, T2).overlaps(ValidityPeriod.from(T1))).isTrue();
        assertThatThrownBy(() -> ValidityPeriod.ALWAYS.overlaps(null)).isInstanceOf(NullPointerException.class);
    }
}
