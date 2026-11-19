package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CountryTest {

    @Test
    void requiresTwoUppercaseLetters() {
        assertThatThrownBy(() -> new Country("gbr", "United Kingdom")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Country("gb", "United Kingdom")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Country("GB", "United Kingdom").alpha2Code()).isEqualTo("GB");
    }

    @Test
    void requiresANonBlankName() {
        assertThatThrownBy(() -> new Country("GB", null)).isInstanceOf(NullPointerException.class).hasMessage("name");
        assertThatThrownBy(() -> new Country("GB", " ")).isInstanceOf(IllegalArgumentException.class);
    }
}
