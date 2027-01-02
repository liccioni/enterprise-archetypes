package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyViewTest {

    private static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), new CurrencyRegistry().currency("GBP"));
    }

    @Test
    void writesAmountsWithoutTrailingZerosOrExponents() {
        assertThat(MoneyView.of(gbp("31.72500"))).isEqualTo(new MoneyView("31.725", "GBP"));
        assertThat(MoneyView.of(gbp("100.00"))).isEqualTo(new MoneyView("100", "GBP"));
        assertThat(MoneyView.of(gbp("0.000"))).isEqualTo(new MoneyView("0", "GBP"));
    }
}
