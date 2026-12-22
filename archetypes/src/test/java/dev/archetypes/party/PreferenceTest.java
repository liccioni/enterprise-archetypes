package dev.archetypes.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PreferenceTest {

    static final PreferenceOption VEGETARIAN =
            new PreferenceOption("lacto ovo vegetarian", "no meat, poultry or shellfish");
    static final PreferenceOption VEGAN = new PreferenceOption("vegan", null);
    static final PreferenceType MEAL = new PreferenceType("economy class meal", "options for an economy class meal",
            List.of(VEGETARIAN, VEGAN), null);

    @Test
    @DisplayName("§4.22 a preference picks one option from its type's range and reads its name and description")
    void picksAnOption() {
        Preference preference = new Preference(MEAL, VEGETARIAN);

        assertThat(preference.type()).isEqualTo(MEAL);
        assertThat(preference.option()).isEqualTo(VEGETARIAN);
        assertThat(preference.optionName()).isEqualTo("lacto ovo vegetarian");
        assertThat(preference.optionDescription()).isEqualTo("no meat, poultry or shellfish");
        assertThat(preference.preferenceWeight()).isNull();
    }

    @Test
    @DisplayName("§4.22 a preference may carry a weight saying how much it matters")
    void weighted() {
        Quantity weight = new Quantity(new BigDecimal("0.8"), Units.ONE);

        assertThat(new Preference(MEAL, VEGAN, weight).preferenceWeight()).isEqualTo(weight);
    }

    @Test
    @DisplayName("§4.22 a preference's option must be one its type offers")
    void optionMustBeOffered() {
        PreferenceOption kosher = new PreferenceOption("kosher", null);

        assertThatThrownBy(() -> new Preference(MEAL, kosher))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§4.22")
                .hasMessageContaining("kosher")
                .hasMessageContaining("economy class meal");
        assertThatThrownBy(() -> new Preference(null, VEGAN))
                .isInstanceOf(NullPointerException.class).hasMessage("type");
        assertThatThrownBy(() -> new Preference(MEAL, null))
                .isInstanceOf(NullPointerException.class).hasMessage("option");
    }

    @Test
    @DisplayName("§4.22 a preference type has a name, an optional description and one or more options")
    void typeFields() {
        assertThat(MEAL.name()).isEqualTo("economy class meal");
        assertThat(MEAL.options()).containsExactly(VEGETARIAN, VEGAN);
        assertThat(MEAL.thing()).isNull();
        assertThat(new PreferenceType("seat", null, List.of(VEGAN), null).description()).isNull();

        assertThatThrownBy(() -> new PreferenceType("seat", null, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§4.22");
        assertThatThrownBy(() -> new PreferenceType(" ", null, List.of(VEGAN), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PreferenceType("seat", " ", List.of(VEGAN), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PreferenceType(null, null, List.of(VEGAN), null))
                .isInstanceOf(NullPointerException.class).hasMessage("name");
        assertThatThrownBy(() -> new PreferenceType("seat", null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("options");
        List<PreferenceOption> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new PreferenceType("seat", null, withNull, null))
                .isInstanceOf(NullPointerException.class).hasMessage("options");
    }

    @Test
    @DisplayName("§4.22 a preference type's options have distinct names, and can be looked up by name")
    void optionNames() {
        assertThatThrownBy(() -> new PreferenceType("meal", null,
                        List.of(VEGAN, new PreferenceOption("vegan", "no animal products")), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§4.22")
                .hasMessageContaining("vegan");

        assertThat(MEAL.option("vegan")).contains(VEGAN);
        assertThat(MEAL.option("kosher")).isEmpty();
    }

    @Test
    @DisplayName("§4.22 a preference type may name the product or service it concerns, and keeps its own options")
    void thingAndCopy() {
        ProductIdentifier flight = new ProductIdentifier("FLIGHT-ECONOMY");
        List<PreferenceOption> options = new ArrayList<>(List.of(VEGAN));
        PreferenceType type = new PreferenceType("meal", null, options, flight);
        options.clear();

        assertThat(type.thing()).isEqualTo(flight);
        assertThat(type.options()).containsExactly(VEGAN);
    }

    @Test
    @DisplayName("§4.22 an option has a name and an optional description")
    void optionFields() {
        assertThat(VEGAN.description()).isNull();
        assertThatThrownBy(() -> new PreferenceOption(null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("name");
        assertThatThrownBy(() -> new PreferenceOption(" ", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PreferenceOption("vegan", "")).isInstanceOf(IllegalArgumentException.class);
    }
}
