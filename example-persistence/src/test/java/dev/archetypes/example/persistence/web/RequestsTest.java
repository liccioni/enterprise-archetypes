package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RequestsTest {

    @Test
    void aTopicCantHoldWhatWouldBreakAPath() {
        assertThat(Requests.topic(null)).isNull();
        assertThat(Requests.topic("billing")).isEqualTo("billing");
        for (String topic : new String[] {"a/b", "a;b", "a\\b"}) {
            assertThatThrownBy(() -> Requests.topic(topic)).as(topic)
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("can't contain");
        }
    }

    @Test
    void aDecimalHasAtMostThirtyEightDigitsEitherSideOfThePoint() {
        assertThat(Requests.decimal(null, "amount")).isNull();
        assertThat(Requests.decimal(new BigDecimal("2.50"), "amount")).isEqualByComparingTo("2.50");
        for (String number : new String[] {"1" + "0".repeat(38), "1E+39", "1E-39"}) {
            assertThatThrownBy(() -> Requests.decimal(new BigDecimal(number), "amount")).as(number)
                    .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("amount has more than 38");
        }
    }

    @Test
    void aCurrencyIsOneTheAppKnows() {
        CurrencyRegistry currencies = new CurrencyRegistry();

        assertThat(Requests.currency(currencies, "GBP").alphabeticCode()).isEqualTo("GBP");
        assertThatThrownBy(() -> Requests.currency(currencies, "XYZ"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no currency XYZ");
        assertThatThrownBy(() -> Requests.currency(currencies, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("currency is required");
    }
}
