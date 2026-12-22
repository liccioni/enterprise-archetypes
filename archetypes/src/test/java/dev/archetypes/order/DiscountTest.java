package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DiscountTest {

    @Test
    @DisplayName("§9.17 a monetary discount deducts an amount from the total")
    void monetary() {
        Discount fiver = new MonetaryDiscount(gbp("5"), "loyal customer");
        assertThat(fiver.apply(gbp("30"))).isEqualTo(gbp("25"));
        assertThat(fiver.reason()).isEqualTo("loyal customer");
    }

    @Test
    @DisplayName("§9.17 a monetary discount never takes the total below zero")
    void monetaryFloorsAtZero() {
        assertThat(new MonetaryDiscount(gbp("50"), "goodwill").apply(gbp("30"))).isEqualTo(gbp("0"));
    }

    @Test
    @DisplayName("§9.17 a monetary discount is a positive amount in the total's currency")
    void monetaryRules() {
        assertThatThrownBy(() -> new MonetaryDiscount(gbp("0"), "nothing"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.17");
        assertThatThrownBy(() -> new MonetaryDiscount(gbp("-1"), "negative"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.17");
        assertThatThrownBy(() -> new MonetaryDiscount(gbp("5"), "x").apply(Fixtures.eur("30")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.17 a percentage discount deducts a share of the total")
    void percentage() {
        Discount fivePercent = new PercentageDiscount(new BigDecimal("5"), "spend £50 or more");
        assertThat(fivePercent.apply(gbp("60"))).isEqualTo(gbp("57"));
        assertThat(new PercentageDiscount(new BigDecimal("100"), "free").apply(gbp("60"))).isEqualTo(gbp("0"));
        assertThat(new PercentageDiscount(new BigDecimal("12.5"), "trade").apply(gbp("10"))).isEqualTo(gbp("8.75"));
    }

    @Test
    @DisplayName("§9.17 a percentage discount is more than 0 and at most 100")
    void percentageRange() {
        for (String bad : new String[] {"0", "-5", "100.01"}) {
            assertThatThrownBy(() -> new PercentageDiscount(new BigDecimal(bad), "x"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.17");
        }
    }

    @Test
    @DisplayName("§9.17 a discount has a reason")
    void needsReason() {
        assertThatThrownBy(() -> new MonetaryDiscount(gbp("5"), " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PercentageDiscount(BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("reason");
        assertThatThrownBy(() -> new MonetaryDiscount(null, "x"))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("amount");
        assertThatThrownBy(() -> new PercentageDiscount(null, "x"))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("percentage");
        assertThatThrownBy(() -> new PercentageDiscount(BigDecimal.ONE, "x").apply(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("total");
    }
}
