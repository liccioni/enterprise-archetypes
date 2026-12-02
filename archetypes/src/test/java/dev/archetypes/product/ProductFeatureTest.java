package dev.archetypes.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductFeatureTest {

    static final ProductFeatureType UPHOLSTERY =
            new ProductFeatureType("upholstery colour", null, Set.of("sand", "black", "blue", "red"));
    static final ProductFeatureType LEGS = new ProductFeatureType("legs", "leg material", Set.of("birch", "aluminum"));

    @Test
    @DisplayName("§7.10 a feature type lists its possible values")
    void featureTypeListsValues() {
        assertThat(UPHOLSTERY.possibleValues()).containsExactlyInAnyOrder("sand", "black", "blue", "red");
        assertThatThrownBy(() -> new ProductFeatureType("legs", null, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductFeatureType("legs", null, Set.of(" ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductFeatureType(" ", null, Set.of("birch")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductFeatureType("legs", null, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.10 a feature's value must be one the type allows")
    void featureValueMustBeAllowed() {
        ProductFeatureInstance black = new ProductFeatureInstance(UPHOLSTERY, "black");
        assertThat(black.name()).isEqualTo("upholstery colour");
        assertThat(black.description()).isNull();
        assertThat(new ProductFeatureInstance(LEGS, "birch").description()).isEqualTo("leg material");
        assertThatThrownBy(() -> new ProductFeatureInstance(UPHOLSTERY, "green"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("upholstery colour");
        assertThatThrownBy(() -> new ProductFeatureInstance(null, "black")).isInstanceOf(NullPointerException.class);
    }
}
