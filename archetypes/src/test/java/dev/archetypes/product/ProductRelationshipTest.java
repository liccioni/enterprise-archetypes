package dev.archetypes.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductRelationshipTest {

    static final ProductIdentifier SMALL_COFFEE = new ProductIdentifier("COFFEE-S");
    static final ProductIdentifier LARGE_COFFEE = new ProductIdentifier("COFFEE-L");

    @Test
    @DisplayName("§7.20 a relationship links a client product type to one or more suppliers")
    void clientAndSuppliers() {
        ProductRelationship upgrade =
                new ProductRelationship(ProductRelationshipKind.UPGRADABLE_TO, SMALL_COFFEE, Set.of(LARGE_COFFEE));

        assertThat(upgrade.client()).isEqualTo(SMALL_COFFEE);
        assertThat(upgrade.suppliers()).containsExactly(LARGE_COFFEE);
        assertThat(ProductRelationshipKind.values()).hasSize(6);
    }

    @Test
    @DisplayName("§7.20 a relationship has at least one supplier, and the client isn't one of them")
    void supplierRules() {
        assertThatThrownBy(() -> new ProductRelationship(ProductRelationshipKind.REPLACED_BY, SMALL_COFFEE, Set.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.20");
        assertThatThrownBy(() -> new ProductRelationship(ProductRelationshipKind.COMPATIBLE_WITH, SMALL_COFFEE,
                        Set.of(SMALL_COFFEE, LARGE_COFFEE)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.20")
                .hasMessageContaining("COFFEE-S");
    }

    @Test
    @DisplayName("§7.20 a relationship needs a kind and a client, and keeps its own copy of the suppliers")
    void requiredFields() {
        assertThatThrownBy(() -> new ProductRelationship(null, SMALL_COFFEE, Set.of(LARGE_COFFEE)))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("kind");
        assertThatThrownBy(() -> new ProductRelationship(ProductRelationshipKind.REPLACED_BY, null,
                        Set.of(LARGE_COFFEE)))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("client");
        assertThatThrownBy(() -> new ProductRelationship(ProductRelationshipKind.REPLACED_BY, SMALL_COFFEE, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("suppliers");

        Set<ProductIdentifier> suppliers = new HashSet<>(Set.of(LARGE_COFFEE));
        ProductRelationship relationship =
                new ProductRelationship(ProductRelationshipKind.SUBSTITUTED_BY, SMALL_COFFEE, suppliers);
        suppliers.clear();
        assertThat(relationship.suppliers()).containsExactly(LARGE_COFFEE);
    }
}
