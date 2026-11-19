package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PersonNameTest {

    @Test
    @DisplayName("§4.15 family name is the only mandatory part of a person's name")
    void onlyFamilyNameIsMandatory() {
        assertThatThrownBy(() -> PersonName.of("Alice", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("familyName");

        PersonName name = PersonName.of(null, "Smith");

        assertThat(name.familyName()).isEqualTo("Smith");
        assertThat(name.givenName()).isNull();
        assertThat(name.prefixes()).isEmpty();
        assertThat(name.middleNames()).isEmpty();
        assertThat(name.suffixes()).isEmpty();
        assertThat(name.uses()).isEmpty();
        assertThat(name.preferredName()).isNull();
        assertThat(name.validity()).isEqualTo(ValidityPeriod.ALWAYS);
    }

    @Test
    void familyNameCantBeBlank() {
        assertThatThrownBy(() -> PersonName.of("Alice", " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullListsMeanEmpty() {
        PersonName name = new PersonName(null, "Alice", null, "Smith", null, null, null, ValidityPeriod.ALWAYS);
        assertThat(name.prefixes()).isEmpty();
        assertThat(name.middleNames()).isEmpty();
    }

    @Test
    void listsAreCopied() {
        List<String> middleNames = new ArrayList<>(List.of("Jane"));
        PersonName name = new PersonName(List.of(), "Alice", middleNames, "Smith", null, List.of(), List.of(),
                ValidityPeriod.ALWAYS);

        middleNames.add("Mary");

        assertThat(name.middleNames()).containsExactly("Jane");
    }

    @Test
    void listElementsMustBeNonBlank() {
        assertThatThrownBy(() -> new PersonName(List.of(), "Alice", List.of(" "), "Smith", null, List.of(), List.of(),
                        ValidityPeriod.ALWAYS))
                .isInstanceOf(IllegalArgumentException.class);
        List<String> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new PersonName(withNull, "Alice", List.of(), "Smith", null, List.of(), List.of(),
                        ValidityPeriod.ALWAYS))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("prefixes");
    }
}
