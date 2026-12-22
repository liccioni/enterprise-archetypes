package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The data comes from the running JDK, so these tests check settled facts, lower bounds and agreement with the
// JDK itself, never exact counts or recently changed entries.
class IsoCountriesTest {

    @Test
    @DisplayName("§11.6 the catalogue holds every ISO 3166 country the JDK knows, sorted by alpha-2 code")
    void allCountries() {
        List<IsoCountryCode> all = IsoCountries.all();

        assertThat(all).hasSizeGreaterThan(240);
        assertThat(all).extracting(IsoCountryCode::alpha2Code)
                .isSorted()
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(
                        java.util.Locale.getISOCountries(java.util.Locale.IsoCountryCode.PART1_ALPHA2));
        assertThat(all).extracting(IsoCountryCode::alpha3Code)
                .containsExactlyInAnyOrderElementsOf(
                        java.util.Locale.getISOCountries(java.util.Locale.IsoCountryCode.PART1_ALPHA3));
        assertThat(all).contains(IsoCountryCode.of("GB"), IsoCountryCode.of("DE"), IsoCountryCode.of("JP"));
    }

    @Test
    @DisplayName("§11.6 the JDK has no numeric codes or official names, so the catalogue leaves them out")
    void noNumericCodeOrOfficialName() {
        assertThat(IsoCountries.all()).allSatisfy(country -> {
            assertThat(country.numericCode()).isNull();
            assertThat(country.officialName()).isNull();
            assertThat(country.shortName()).isNotBlank();
        });
    }

    @Test
    @DisplayName("§11.6 a country is found by its alpha-2 code")
    void byAlpha2() {
        assertThat(IsoCountries.byAlpha2("DE")).get().satisfies(germany -> {
            assertThat(germany.shortName()).isEqualTo("Germany");
            assertThat(germany.alpha3Code()).isEqualTo("DEU");
        });
        assertThat(IsoCountries.byAlpha2("ZZ")).isEmpty();
        assertThat(IsoCountries.byAlpha2("de")).isEmpty();
        assertThatThrownBy(() -> IsoCountries.byAlpha2(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alpha2Code");
    }

    @Test
    @DisplayName("§11.6 a country is found by its alpha-3 code")
    void byAlpha3() {
        assertThat(IsoCountries.byAlpha3("DEU")).contains(IsoCountryCode.of("DE"));
        assertThat(IsoCountries.byAlpha3("GBR")).get().extracting(IsoCountryCode::shortName)
                .isEqualTo("United Kingdom");
        assertThat(IsoCountries.byAlpha3("ZZZ")).isEmpty();
        assertThat(IsoCountries.byAlpha3("DE")).isEmpty();
        assertThatThrownBy(() -> IsoCountries.byAlpha3(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alpha3Code");
    }

    @Test
    @DisplayName("§11.6 a catalogue country equals one built by hand with the same alpha-2 code")
    void equalsHandBuilt() {
        IsoCountryCode handBuilt = new IsoCountryCode("DE", "Germany", "DEU", "276", "Federal Republic of Germany",
                null);
        assertThat(IsoCountries.byAlpha2("DE")).contains(handBuilt);
    }
}
