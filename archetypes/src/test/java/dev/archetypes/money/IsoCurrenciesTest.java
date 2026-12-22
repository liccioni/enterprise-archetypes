package dev.archetypes.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountries;
import dev.archetypes.common.IsoCountryCode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The data comes from the running JDK and, for which country uses which currency, today's date. These tests
// check long-settled facts, lower bounds and agreement with the JDK itself, never exact counts or recent changes.
class IsoCurrenciesTest {

    @Test
    @DisplayName("§11.5 the catalogue holds every ISO 4217 code the JDK knows, historic ones included")
    void codes() {
        assertThat(List.copyOf(IsoCurrencies.codes()))
                .hasSizeGreaterThan(150)
                .isSorted()
                .contains("GBP", "EUR", "USD", "JPY", "XAU", "DEM")
                .allMatch(code -> code.matches("[A-Z]{3}"))
                .hasSameSizeAs(java.util.Currency.getAvailableCurrencies());
    }

    @Test
    @DisplayName("§11.6 a currency is accepted in the countries whose current tender it is")
    void countriesUsing() {
        assertThat(IsoCurrencies.countriesUsing("GBP")).contains(IsoCountryCode.of("GB"));
        assertThat(IsoCurrencies.countriesUsing("EUR"))
                .contains(IsoCountryCode.of("DE"), IsoCountryCode.of("FR"))
                .doesNotContain(IsoCountryCode.of("GB"))
                .extracting(IsoCountryCode::alpha2Code)
                .isSorted();
        assertThat(IsoCurrencies.countriesUsing("DEM")).isEmpty();
        assertThat(IsoCurrencies.countriesUsing("XAU")).isEmpty();
        assertThat(IsoCurrencies.countriesUsing("QQQ")).isEmpty();
        assertThatThrownBy(() -> IsoCurrencies.countriesUsing(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alphabeticCode");
    }

    @Test
    @DisplayName("§11.6 a country's current currency")
    void currencyCodeOf() {
        assertThat(IsoCurrencies.currencyCodeOf(IsoCountryCode.of("GB"))).contains("GBP");
        assertThat(IsoCurrencies.currencyCodeOf(IsoCountryCode.of("JP"))).contains("JPY");
        assertThat(IsoCurrencies.currencyCodeOf(IsoCountryCode.of("AQ"))).isEmpty();
        assertThat(IsoCurrencies.currencyCodeOf(new IsoCountryCode("ZZ", "Nowhere"))).isEmpty();
        assertThatThrownBy(() -> IsoCurrencies.currencyCodeOf(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("country");
    }

    @Test
    @DisplayName("§11.6 every country with a currency is among that currency's countries")
    void bothWaysAgree() {
        assertThat(IsoCountries.all()).allSatisfy(country -> IsoCurrencies.currencyCodeOf(country)
                .ifPresent(code -> assertThat(IsoCurrencies.countriesUsing(code)).contains(country)));
    }
}
