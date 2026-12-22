package dev.archetypes.money;

import static dev.archetypes.money.MoneyTest.EUR;
import static dev.archetypes.money.MoneyTest.GBP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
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

    private static final ExchangeRateType BANK = new ExchangeRateType("bank", "for banks", ValidityPeriod.ALWAYS,
            List.of(RuleSet.of("banks", Rule.builder("isBank").proposition("partyIsBank").build())));
    private static final ExchangeRateType PROMO =
            new ExchangeRateType("promo", null, ValidityPeriod.between(JAN, FEB), List.of());

    private static ExchangeRate eurUsd(String rate, ValidityPeriod validity, String type) {
        return new ExchangeRate(EUR, USD, new BigDecimal(rate), validity, type);
    }

    private static RuleContext party(boolean bank) {
        return RuleContext.named("party").withProposition("partyIsBank", bank);
    }

    private static CurrencyConverter withTypes() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        converter.addExchangeRateType(BANK);
        converter.addExchangeRateType(PROMO);
        return converter;
    }

    @Test
    @DisplayName("§11.8.2 the converter keeps exchange rate types, one per identifier")
    void keepsTypes() {
        CurrencyConverter converter = withTypes();
        assertThat(converter.exchangeRateTypes()).containsExactly(BANK, PROMO);
        assertThat(converter.findExchangeRateType("bank")).contains(BANK);
        assertThat(converter.findExchangeRateType("retail")).isEmpty();
        assertThatThrownBy(() -> converter.addExchangeRateType(ExchangeRateType.of("bank")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§11.8.2");
        assertThatThrownBy(() -> converter.addExchangeRateType(null))
                .isInstanceOf(NullPointerException.class).hasMessage("type");
        assertThatThrownBy(() -> converter.findExchangeRateType(null))
                .isInstanceOf(NullPointerException.class).hasMessage("identifier");
    }

    @Test
    @DisplayName("§11.8.2 a rate's type must be one the converter keeps")
    void unknownType() {
        CurrencyConverter converter = new InMemoryCurrencyConverter();
        assertThatThrownBy(() -> converter.addExchangeRate(eurUsd("0.87", ValidityPeriod.ALWAYS, "bank")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§11.8.2");
    }

    @Test
    @DisplayName("§11.8.1 rates of different types for one pair may overlap; rates of one type may not")
    void overlapPerType() {
        CurrencyConverter converter = withTypes();
        ExchangeRate standard = eurUsd("0.86", ValidityPeriod.ALWAYS);
        ExchangeRate bank = eurUsd("0.87", ValidityPeriod.ALWAYS, "bank");
        ExchangeRate promo = eurUsd("0.88", ValidityPeriod.between(JAN, FEB), "promo");
        converter.addExchangeRate(standard);
        converter.addExchangeRate(bank);
        converter.addExchangeRate(promo);
        assertThatThrownBy(() -> converter.addExchangeRate(eurUsd("0.9", ValidityPeriod.from(FEB), "bank")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(converter.exchangeRateAt(EUR, USD, JAN)).contains(standard);
        assertThat(converter.exchangeRates(EUR, USD, ValidityPeriod.ALWAYS)).containsExactly(standard);
        assertThat(converter.exchangeRateAt(EUR, USD, "bank", JAN)).contains(bank);
        assertThat(converter.exchangeRateAt(EUR, USD, null, JAN)).contains(standard);
        assertThat(converter.exchangeRates(EUR, USD, "promo", ValidityPeriod.ALWAYS)).containsExactly(promo);
        assertThat(converter.exchangeRates(EUR, USD, "promo", ValidityPeriod.from(FEB))).isEmpty();
    }

    @Test
    @DisplayName("§11.8.1 the applicable rates are those whose type is in force and whose rules hold")
    void applicableRates() {
        CurrencyConverter converter = withTypes();
        ExchangeRate standard = eurUsd("0.86", ValidityPeriod.ALWAYS);
        ExchangeRate bank = eurUsd("0.87", ValidityPeriod.ALWAYS, "bank");
        ExchangeRate promo = eurUsd("0.88", ValidityPeriod.ALWAYS, "promo");
        converter.addExchangeRate(standard);
        converter.addExchangeRate(promo);
        converter.addExchangeRate(bank);
        Instant midJanuary = Instant.parse("2026-01-15T00:00:00Z");

        assertThat(converter.applicableExchangeRates(EUR, USD, midJanuary, party(true)))
                .containsExactly(bank, promo, standard);
        assertThat(converter.applicableExchangeRates(EUR, USD, midJanuary, party(false)))
                .containsExactly(promo, standard);
        assertThat(converter.applicableExchangeRates(EUR, USD, FEB, party(false))).containsExactly(standard);
        assertThat(converter.applicableExchangeRates(USD, EUR, FEB, party(true))).isEmpty();
    }

    @Test
    @DisplayName("§11.8.1 a typed rate is only applicable while the rate itself is valid")
    void applicableNeedsValidRate() {
        CurrencyConverter converter = withTypes();
        ExchangeRate bank = eurUsd("0.87", ValidityPeriod.from(FEB), "bank");
        converter.addExchangeRate(bank);
        assertThat(converter.applicableExchangeRates(EUR, USD, JAN, party(true))).isEmpty();
        assertThat(converter.applicableExchangeRates(EUR, USD, FEB, party(true))).containsExactly(bank);
    }

    @Test
    @DisplayName("§11.8.1 a missing fact in the context is an error, not a refusal")
    void applicableMissingFact() {
        CurrencyConverter converter = withTypes();
        converter.addExchangeRate(eurUsd("0.87", ValidityPeriod.ALWAYS, "bank"));
        assertThatThrownBy(() -> converter.applicableExchangeRates(EUR, USD, JAN, RuleContext.named("empty")))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> converter.applicableExchangeRates(USD, EUR, JAN, RuleContext.named("empty")))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> converter.applicableExchangeRates(EUR, USD, JAN, null))
                .isInstanceOf(NullPointerException.class).hasMessage("context");
        assertThatThrownBy(() -> converter.applicableExchangeRates(EUR, USD, null, party(true)))
                .isInstanceOf(NullPointerException.class).hasMessage("at");
    }
}
