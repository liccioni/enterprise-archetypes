package dev.archetypes.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.quantity.RoundingPolicy;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

    static final Currency GBP = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));
    static final Currency EUR = Currency.iso("EUR", "€", "c", List.of(IsoCountryCode.of("DE"), IsoCountryCode.of("FR")));

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    static Money eur(String amount) {
        return new Money(new BigDecimal(amount), EUR);
    }

    @Test
    @DisplayName("§11.7.1 money adds and subtracts only in the same currency")
    void addAndSubtract() {
        assertThat(gbp("2.50").add(gbp("1.25"))).isEqualTo(gbp("3.75"));
        assertThat(gbp("2.50").subtract(gbp("1.25"))).isEqualTo(gbp("1.25"));
        assertThatThrownBy(() -> gbp("1").add(eur("1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§11.7.1");
        assertThatThrownBy(() -> gbp("1").subtract(eur("1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§11.7.1");
    }

    @Test
    @DisplayName("§11.7.1 money scales by a number")
    void scaleByNumber() {
        assertThat(gbp("10").multiply(new BigDecimal("1.5"))).isEqualTo(gbp("15"));
        assertThat(gbp("10").divide(new BigDecimal("4"))).isEqualTo(gbp("2.5"));
        assertThat(gbp("10").divide(new BigDecimal("3")).amount().precision()).isEqualTo(34);
        assertThatThrownBy(() -> gbp("10").divide(BigDecimal.ZERO)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("§11.7.2 money compares only in the same currency")
    void comparisons() {
        assertThat(gbp("2").greaterThan(gbp("1"))).isTrue();
        assertThat(gbp("1").lessThan(gbp("2"))).isTrue();
        assertThat(gbp("1").lessThan(gbp("1"))).isFalse();
        assertThat(gbp("1").equalTo(gbp("1.00"))).isTrue();
        assertThat(gbp("1").equalTo(gbp("2"))).isFalse();
        assertThatThrownBy(() -> gbp("1").equalTo(eur("1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§11.7.2");
        assertThatThrownBy(() -> gbp("1").greaterThan(eur("1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gbp("1").lessThan(eur("1"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§11.7.3 rounding money works as for any quantity")
    void rounding() {
        assertThat(gbp("0.175").round(RoundingPolicy.round(2, 5))).isEqualTo(gbp("0.18"));
    }

    @Test
    @DisplayName("§11.7 amounts compare by value, whatever their scale")
    void valueEquality() {
        assertThat(gbp("10")).isEqualTo(gbp("10.00")).hasSameHashCodeAs(gbp("10.00"));
        assertThat(gbp("10")).isNotEqualTo(eur("10"));
        assertThat(gbp("10")).isNotEqualTo(gbp("10.01")).isNotEqualTo(new BigDecimal("10"));
    }

    @Test
    void amountAndCurrencyAreMandatory() {
        assertThatThrownBy(() -> new Money(null, GBP)).isInstanceOf(NullPointerException.class).hasMessage("amount");
        assertThatThrownBy(() -> new Money(BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("currency");
    }
}
