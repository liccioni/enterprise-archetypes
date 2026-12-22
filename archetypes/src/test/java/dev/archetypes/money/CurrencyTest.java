package dev.archetypes.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.GeneralLocale;
import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.Locale;
import dev.archetypes.common.ValidityPeriod;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CurrencyTest {

    private static final List<Locale> UK = List.of(IsoCountryCode.of("GB"));

    private static Currency gbp(String alphabeticCode, String name, String minorUnitSymbol, String ratio, boolean iso) {
        return new Currency(alphabeticCode, name, null, null, "£", minorUnitSymbol,
                ratio == null ? null : new BigDecimal(ratio), ValidityPeriod.ALWAYS, iso, UK);
    }

    @Test
    @DisplayName("§11.5 a currency is identified by its alphabetic code")
    void identifiedByAlphabeticCode() {
        Currency a = gbp("GBP", "Pound Sterling", "p", "100", true);
        Currency b = gbp("GBP", "British Pound", "p", "100", true);
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(gbp("GBX", "Pound Sterling", "p", "100", false));
        assertThat(a).isNotEqualTo("GBP");
    }

    @Test
    @DisplayName("§11.5 an ISO currency has ISO 4217 codes")
    void isoCurrency() {
        Currency pound = Currency.iso("GBP", "£", "p", UK);
        assertThat(pound.iso()).isTrue();
        assertThat(pound.name()).isEqualTo("British Pound");
        assertThat(pound.numericCode()).isEqualTo("826");
        assertThat(pound.ratioOfMinorUnitToMajorUnit()).isEqualByComparingTo("100");
        assertThat(pound.symbol()).isEqualTo("£");
        assertThat(pound.locales()).containsExactlyElementsOf(UK);

        assertThat(Currency.iso("JPY", "¥", null, List.of(IsoCountryCode.of("JP"))).ratioOfMinorUnitToMajorUnit())
                .isEqualByComparingTo("1");
        assertThatThrownBy(() -> Currency.iso("XXQ", "?", null, UK)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gbp("gbp", "Pound Sterling", "p", "100", true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Currency("GBP", "Pound Sterling", null, "82", "£", "p", new BigDecimal("100"),
                        ValidityPeriod.ALWAYS, true, UK))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§11.6 an ISO currency can take its locales from the catalogue")
    void isoCurrencyWithCatalogueLocales() {
        Currency euro = Currency.iso("EUR", "€", "c");
        assertThat(euro).isEqualTo(Currency.iso("EUR", "€", "c", UK));
        assertThat(euro.numericCode()).isEqualTo("978");
        assertThat(euro.locales()).containsExactlyElementsOf(IsoCurrencies.countriesUsing("EUR"))
                .contains(IsoCountryCode.of("DE"), IsoCountryCode.of("FR"));

        assertThatThrownBy(() -> Currency.iso("DEM", "DM", "Pf"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEM");
        assertThatThrownBy(() -> Currency.iso("XXQ", "?", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown ISO 4217 code");
        assertThatThrownBy(() -> Currency.iso(null, "€", "c"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alphabeticCode");
    }

    @Test
    @DisplayName("§11.5 a non-ISO currency")
    void nonIsoCurrency() {
        Currency miles = Currency.nonIso("AAM", "AAdvantage Mile", "mi",
                List.of(new GeneralLocale("AA", "AAdvantage", null)));
        assertThat(miles.iso()).isFalse();
        assertThat(miles.minorUnitSymbol()).isNull();
        assertThat(miles.ratioOfMinorUnitToMajorUnit()).isEqualByComparingTo("1");
        assertThat(miles.definition()).isNull();
    }

    @Test
    @DisplayName("§11.5 a currency without a minor unit has ratio 1")
    void ratioWithoutMinorUnit() {
        assertThatThrownBy(() -> gbp("GBP", "Pound Sterling", null, "100", true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gbp("GBP", "Pound Sterling", "p", "0", true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gbp("GBP", "Pound Sterling", "p", null, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("ratioOfMinorUnitToMajorUnit");
        assertThat(gbp("GBP", "Pound Sterling", null, "1.0", true).ratioOfMinorUnitToMajorUnit())
                .isEqualByComparingTo("1");
    }

    @Test
    @DisplayName("§11.5 a currency is accepted in at least one locale")
    void acceptedSomewhere() {
        assertThatThrownBy(() -> Currency.iso("GBP", "£", "p", List.of())).isInstanceOf(IllegalArgumentException.class);
        List<Locale> locales = new ArrayList<>(UK);
        Currency pound = Currency.iso("GBP", "£", "p", locales);
        locales.add(IsoCountryCode.of("GG"));
        assertThat(pound.locales()).hasSize(1);
    }

    @Test
    void mandatoryValues() {
        assertThatThrownBy(() -> gbp("GBP", " ", "p", "100", true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gbp(null, "Pound Sterling", "p", "100", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alphabeticCode");
        assertThatThrownBy(() -> new Currency("GBP", "Pound Sterling", null, null, "£", "p", BigDecimal.TEN, null,
                        true, UK))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("validity");
    }
}
