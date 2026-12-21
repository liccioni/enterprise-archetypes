package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LocaleTest {

    @Test
    @DisplayName("§11.6 an ISO country code is two upper-case letters")
    void alpha2CodeIsTwoUpperCaseLetters() {
        assertThatThrownBy(() -> new IsoCountryCode("gb", "United Kingdom")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IsoCountryCode("GBR", "United Kingdom"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IsoCountryCode(null, "United Kingdom"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("alpha2Code");
        assertThatThrownBy(() -> new IsoCountryCode("GB", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("shortName");
        assertThatThrownBy(() -> new IsoCountryCode("GB", " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§11.6 optional ISO codes are checked when given")
    void optionalCodesAreChecked() {
        assertThatThrownBy(() -> new IsoCountryCode("GB", "United Kingdom", "GB", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IsoCountryCode("AL", "Albania", null, "8", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new IsoCountryCode("AL", "Albania", "ALB", "008", "Republic of Albania", null).numericCode())
                .isEqualTo("008");
        assertThatThrownBy(() -> new IsoCountryCode("AL", "Albania", null, null, " ", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§11.6 a country's identifier is its alpha-2 code and its name the short name")
    void identifierAndName() {
        Locale germany = new IsoCountryCode("DE", "Germany");
        assertThat(germany.identifier()).isEqualTo("DE");
        assertThat(germany.name()).isEqualTo("Germany");
        assertThat(germany.description()).isNull();
    }

    @Test
    @DisplayName("§11.6 of() reads the JDK's ISO 3166 data")
    void ofReadsTheJdk() {
        IsoCountryCode germany = IsoCountryCode.of("DE");
        assertThat(germany.shortName()).isEqualTo("Germany");
        assertThat(germany.alpha3Code()).isEqualTo("DEU");
        assertThatThrownBy(() -> IsoCountryCode.of("ZZ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§11.6 locales are equal by identifier")
    void equalByIdentifier() {
        assertThat(IsoCountryCode.of("GB")).isEqualTo(new IsoCountryCode("GB", "UK"));
        assertThat(IsoCountryCode.of("GB")).hasSameHashCodeAs(new IsoCountryCode("GB", "UK"));
        assertThat(new GeneralLocale("AA", "AAdvantage", null)).isEqualTo(new GeneralLocale("AA", "Other", "x"));
        assertThat(new GeneralLocale("AA", "AAdvantage", null)).isNotEqualTo(new GeneralLocale("BA", "AAdvantage", null));
        assertThat(new GeneralLocale("AA", "AAdvantage", null))
                .hasSameHashCodeAs(new GeneralLocale("AA", "Other", "x"));
        assertThat(IsoCountryCode.of("GB")).isNotEqualTo(IsoCountryCode.of("FR"));
    }

    @Test
    @DisplayName("§11.6 a country and a general locale with the same identifier are different locales")
    void countryIsNotAGeneralLocale() {
        IsoCountryCode country = IsoCountryCode.of("GB");
        GeneralLocale general = new GeneralLocale("GB", "Great Britain loyalty scheme", null);

        assertThat(country).isNotEqualTo(general);
        assertThat(general).isNotEqualTo(country);
    }

    @Test
    @DisplayName("§11.6 a general locale names a context such as a loyalty programme")
    void generalLocale() {
        Locale programme = new GeneralLocale("AA", "AAdvantage", "a frequent flyer programme");
        assertThat(programme.name()).isEqualTo("AAdvantage");
        assertThatThrownBy(() -> new GeneralLocale(" ", "AAdvantage", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeneralLocale("AA", null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("name");
        assertThatThrownBy(() -> new GeneralLocale("AA", "AAdvantage", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
