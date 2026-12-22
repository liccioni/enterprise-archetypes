package dev.archetypes.product;

import static dev.archetypes.product.ProductRelationshipKind.COMPATIBLE_WITH;
import static dev.archetypes.product.ProductRelationshipKind.COMPLEMENTED_BY;
import static dev.archetypes.product.ProductRelationshipKind.INCOMPATIBLE_WITH;
import static dev.archetypes.product.ProductRelationshipKind.REPLACED_BY;
import static dev.archetypes.product.ProductRelationshipKind.SUBSTITUTED_BY;
import static dev.archetypes.product.ProductRelationshipKind.UPGRADABLE_TO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductRelationshipsTest {

    static final ProductIdentifier BURGER = new ProductIdentifier("BURGER");
    static final ProductIdentifier DOUBLE_BURGER = new ProductIdentifier("BURGER-2");
    static final ProductIdentifier FRIES = new ProductIdentifier("FRIES");
    static final ProductIdentifier SALAD = new ProductIdentifier("SALAD");
    static final ProductIdentifier VEGGIE_BURGER = new ProductIdentifier("BURGER-V");
    static final ProductIdentifier OLD_BURGER = new ProductIdentifier("BURGER-1999");

    static ProductRelationship rel(ProductRelationshipKind kind, ProductIdentifier client, ProductIdentifier... to) {
        return new ProductRelationship(kind, client, Set.of(to));
    }

    static ProductRelationships menu() {
        ProductRelationships relationships = new ProductRelationships();
        relationships.add(rel(UPGRADABLE_TO, BURGER, DOUBLE_BURGER));
        relationships.add(rel(COMPLEMENTED_BY, BURGER, FRIES));
        relationships.add(rel(COMPLEMENTED_BY, BURGER, SALAD));
        relationships.add(rel(SUBSTITUTED_BY, BURGER, VEGGIE_BURGER));
        relationships.add(rel(REPLACED_BY, OLD_BURGER, BURGER));
        return relationships;
    }

    @Test
    @DisplayName("§7.21 up-selling offers the upgrades and cross-selling the complements, never mixed")
    void upSellAndCrossSell() {
        ProductRelationships menu = menu();

        assertThat(menu.upgradesFor(BURGER)).containsExactly(DOUBLE_BURGER);
        assertThat(menu.complementsFor(BURGER)).containsExactlyInAnyOrder(FRIES, SALAD);
        assertThat(menu.substitutesFor(BURGER)).containsExactly(VEGGIE_BURGER);
        assertThat(menu.suppliersOf(BURGER, REPLACED_BY)).isEmpty();
    }

    @Test
    @DisplayName("§7.20 a replaced product is obsolete and names what replaces it")
    void replaced() {
        ProductRelationships menu = menu();

        assertThat(menu.isReplaced(OLD_BURGER)).isTrue();
        assertThat(menu.replacementsFor(OLD_BURGER)).containsExactly(BURGER);
        assertThat(menu.isReplaced(BURGER)).isFalse();
    }

    @Test
    @DisplayName("§7.20 relationships are directed: an upgrade isn't an upgrade the other way")
    void directed() {
        ProductRelationships menu = menu();

        assertThat(menu.upgradesFor(DOUBLE_BURGER)).isEmpty();
        assertThat(menu.complementsFor(FRIES)).isEmpty();
        assertThat(menu.relationshipsOf(BURGER)).hasSize(4);
        assertThat(menu.relationshipsOf(FRIES)).isEmpty();
    }

    @Test
    @DisplayName("§7.20 compatibility holds both ways, since the book gives it no direction")
    void compatibilityBothWays() {
        ProductRelationships parts = new ProductRelationships();
        parts.add(rel(COMPATIBLE_WITH, BURGER, FRIES));
        parts.add(rel(INCOMPATIBLE_WITH, SALAD, BURGER));

        assertThat(parts.areCompatible(BURGER, FRIES)).isTrue();
        assertThat(parts.areCompatible(FRIES, BURGER)).isTrue();
        assertThat(parts.areIncompatible(BURGER, SALAD)).isTrue();
        assertThat(parts.areIncompatible(SALAD, BURGER)).isTrue();
        assertThat(parts.areCompatible(BURGER, SALAD)).isFalse();
        assertThat(parts.areIncompatible(FRIES, SALAD)).isFalse();
    }

    @Test
    @DisplayName("§7.20 a pair can't be both compatible and incompatible, whichever way round")
    void noContradictions() {
        ProductRelationships parts = new ProductRelationships();
        parts.add(rel(COMPATIBLE_WITH, BURGER, FRIES, SALAD));

        assertThatThrownBy(() -> parts.add(rel(INCOMPATIBLE_WITH, BURGER, SALAD)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.20")
                .hasMessageContaining("SALAD");
        assertThatThrownBy(() -> parts.add(rel(INCOMPATIBLE_WITH, FRIES, BURGER)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.20");
        parts.add(rel(INCOMPATIBLE_WITH, FRIES, SALAD));
        assertThatThrownBy(() -> parts.add(rel(COMPATIBLE_WITH, SALAD, FRIES)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.20");

        assertThatThrownBy(() -> parts.add(rel(INCOMPATIBLE_WITH, BURGER, VEGGIE_BURGER, SALAD)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("SALAD");
        assertThat(parts.areIncompatible(BURGER, VEGGIE_BURGER)).isFalse();
    }

    @Test
    @DisplayName("§7.20 once a compatibility is removed, the pair can be recorded as incompatible")
    void oppositeAfterRemove() {
        ProductRelationships parts = new ProductRelationships();
        ProductRelationship compatible = rel(COMPATIBLE_WITH, BURGER, SALAD);
        parts.add(compatible);
        parts.remove(compatible);

        parts.add(rel(INCOMPATIBLE_WITH, SALAD, BURGER));
        assertThat(parts.areIncompatible(BURGER, SALAD)).isTrue();
        assertThatThrownBy(() -> parts.areCompatible(null, SALAD))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("a");
    }

    @Test
    @DisplayName("§7.20 a relationship can be removed, and adding the same one twice keeps one")
    void removeAndDuplicates() {
        ProductRelationships menu = menu();
        ProductRelationship fries = rel(COMPLEMENTED_BY, BURGER, FRIES);

        menu.add(fries);
        assertThat(menu.relationshipsOf(BURGER)).hasSize(4);
        assertThat(menu.remove(fries)).isTrue();
        assertThat(menu.remove(fries)).isFalse();
        assertThat(menu.complementsFor(BURGER)).containsExactly(SALAD);
        assertThatThrownBy(() -> menu.add(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> menu.upgradesFor(null)).isInstanceOf(NullPointerException.class);
    }
}
