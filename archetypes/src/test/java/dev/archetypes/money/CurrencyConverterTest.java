package dev.archetypes.money;

import static dev.archetypes.money.MoneyTest.EUR;
import static dev.archetypes.money.MoneyTest.GBP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CurrencyConverterTest {

    private static final Currency USD = Currency.iso("USD", "$", "¢", List.of(IsoCountryCode.of("US")));
    private static final Instant JAN = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant FEB = Instant.parse("2026-02-01T00:00:00Z");
    private static final ExchangeRate EUR_USD =
            new ExchangeRate(EUR, USD, new BigDecimal("0.860453"), ValidityPeriod.ALWAYS);

    private static ExchangeRate eurUsd(String rate, ValidityPeriod validity) {
        return new ExchangeRate(EUR, USD, new BigDecimal(rate), validity);
    }

    @Test
    @DisplayName("§11.8.2 exchanging applies the rate, unrounded")
    void exchange() {
        Money dollars = new InMemoryCurrencyConverter().exchange(new Money(new BigDecimal("100"), EUR), USD, EUR_USD);
        assertThat(dollars).isEqualTo(new Money(new BigDecimal("86.0453"), USD));
    }

    @Test
    @DisplayName("§11.8.2 the rate must match both currencies")
    void rateMustMatch() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        assertThatThrownBy(() -> converter.exchange(new Money(BigDecimal.TEN, GBP), USD, EUR_USD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§11.8.2");
        assertThatThrownBy(() -> converter.exchange(new Money(BigDecimal.TEN, EUR), GBP, EUR_USD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§11.8.2");
    }

    @Test
    @DisplayName("§11.8.1 exchange rates have a history")
    void history() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        ExchangeRate february = eurUsd("0.870000", ValidityPeriod.from(FEB));
        ExchangeRate january = eurUsd("0.860453", ValidityPeriod.between(JAN, FEB));
        converter.addExchangeRate(february);
        converter.addExchangeRate(january);

        assertThat(converter.exchangeRateAt(EUR, USD, Instant.parse("2026-02-10T00:00:00Z"))).contains(february);
        assertThat(converter.exchangeRateAt(EUR, USD, JAN)).contains(january);
        assertThat(converter.exchangeRateAt(EUR, USD, Instant.parse("2025-12-31T00:00:00Z"))).isEmpty();
        assertThat(converter.exchangeRates(EUR, USD, ValidityPeriod.ALWAYS)).containsExactly(january, february);
        assertThat(converter.exchangeRates(EUR, USD, ValidityPeriod.from(FEB))).containsExactly(february);
        assertThat(converter.exchangeRates(USD, EUR, ValidityPeriod.ALWAYS)).isEmpty();
    }

    @Test
    @DisplayName("§11.8.1 a rate with no start sorts first")
    void openStartSortsFirst() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        ExchangeRate later = eurUsd("0.87", ValidityPeriod.from(JAN));
        ExchangeRate earlier = eurUsd("0.85", new ValidityPeriod(null, JAN));
        converter.addExchangeRate(later);
        converter.addExchangeRate(earlier);
        assertThat(converter.exchangeRates(EUR, USD, ValidityPeriod.ALWAYS)).containsExactly(earlier, later);
    }

    @Test
    @DisplayName("§11.8.1 rates are kept per pair of currencies, so other pairs may overlap")
    void ratesArePerPair() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        ExchangeRate eurGbp = new ExchangeRate(EUR, GBP, new BigDecimal("0.83"), ValidityPeriod.ALWAYS);
        converter.addExchangeRate(EUR_USD);
        converter.addExchangeRate(eurGbp);

        assertThat(converter.exchangeRateAt(EUR, GBP, JAN)).contains(eurGbp);
        assertThat(converter.exchangeRates(EUR, USD, ValidityPeriod.ALWAYS)).containsExactly(EUR_USD);
    }

    @Test
    void overlappingRatesForOnePairAreRefused() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        converter.addExchangeRate(eurUsd("0.86", ValidityPeriod.from(JAN)));
        assertThatThrownBy(() -> converter.addExchangeRate(eurUsd("0.87", ValidityPeriod.from(FEB))))
                .isInstanceOf(IllegalArgumentException.class);
        converter.addExchangeRate(new ExchangeRate(USD, EUR, new BigDecimal("1.16"), ValidityPeriod.from(JAN)));
        assertThat(converter.exchangeRates(USD, EUR, ValidityPeriod.ALWAYS)).hasSize(1);
    }

    @Test
    void malformedRatesAreRefused() {
        assertThatThrownBy(() -> new ExchangeRate(EUR, USD, BigDecimal.ZERO, ValidityPeriod.ALWAYS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExchangeRate(EUR, EUR, BigDecimal.ONE, ValidityPeriod.ALWAYS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExchangeRate(EUR, USD, BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("validity");
    }
}
