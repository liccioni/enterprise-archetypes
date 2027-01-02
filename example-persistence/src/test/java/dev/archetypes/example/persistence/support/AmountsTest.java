package dev.archetypes.example.persistence.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AmountsTest {

    @Test
    void anAmountThatFitsTheColumnGoesInUnchanged() {
        BigDecimal widest = new BigDecimal("9999999999999999999999.9999999999999999");
        BigDecimal paddedWithZeros = new BigDecimal("2.500000000000000000000");

        assertThat(Amounts.toColumn(widest)).isSameAs(widest);
        assertThat(Amounts.toColumn(paddedWithZeros)).isSameAs(paddedWithZeros);
    }

    @Test
    void anAmountTooFineForTheColumnIsRefusedRatherThanRounded() {
        assertThatThrownBy(() -> Amounts.toColumn(new BigDecimal("0.00000000000000001")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amount 0.00000000000000001 doesn't fit DECIMAL(38, 16)");
    }

    @Test
    void anAmountTooLargeForTheColumnIsRefused() {
        assertThatThrownBy(() -> Amounts.toColumn(new BigDecimal("10000000000000000000000")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amount 10000000000000000000000 doesn't fit DECIMAL(38, 16)");
    }

    @Test
    void anAmountComesBackWithoutThePaddingTheColumnAdds() {
        assertThat(Amounts.fromColumn(new BigDecimal("2.5000000000000000"))).hasToString("2.5");
        assertThat(Amounts.fromColumn(new BigDecimal("100.0000000000000000"))).hasToString("100");
    }
}
