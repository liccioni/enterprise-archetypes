package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductCatalogTest {

    static ProductType type(String id, String name, String price) {
        return new ProductType(new ProductIdentifier(id), name, null, List.of(), List.of(), List.of(new Price(gbp(price))));
    }

    final ProductCatalog catalog = new InMemoryProductCatalog();
    final ProductType bayerAspirin = type("ASP-BAYER", "Aspirin 300mg", "3.00");
    final ProductType ownBrandAspirin = type("ASP-OWN", "aspirin 300mg", "0.50");

    @Test
    @DisplayName("§7.12 adding a type makes an entry keyed by its product identifier")
    void addTypeMakesEntry() {
        ProductType widget = type("WIDGET-1", "Widget", "2.50");
        CatalogEntry entry = catalog.addProductType(widget);
        assertThat(entry.catalogIdentifier()).isEqualTo("WIDGET-1");
        assertThat(entry.products()).containsExactly(widget.id());
        assertThat(catalog.findEntry("WIDGET-1")).contains(entry);
        assertThat(catalog.findProductTypeByProductIdentifier(widget.id())).contains(widget);
        assertThat(catalog.findProductTypeByCatalogIdentifier("WIDGET-1")).containsExactly(widget);
    }

    @Test
    @DisplayName("§7.12 one entry may stand for several types")
    void entryForSeveralTypes() {
        catalog.addEntry("ASPIRIN-300", "generic aspirin", Set.of("pharmacy", "pain relief"), bayerAspirin);
        CatalogEntry entry = catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        assertThat(entry.products()).containsExactly(bayerAspirin.id(), ownBrandAspirin.id());
        assertThat(catalog.findProductTypeByCatalogIdentifier("ASPIRIN-300"))
                .containsExactly(bayerAspirin, ownBrandAspirin);
        assertThat(catalog.findProductTypeByCatalogIdentifier("NOTHING")).isEmpty();
    }

    @Test
    @DisplayName("§7.12 catalog identifiers are unique")
    void uniqueCatalogIdentifiers() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        assertThatThrownBy(() -> catalog.addEntry("ASPIRIN-300", null, Set.of(), ownBrandAspirin))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ASPIRIN-300");
        assertThatThrownBy(() -> catalog.addProductType("PARACETAMOL", ownBrandAspirin))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("PARACETAMOL");
        assertThatThrownBy(() -> new CatalogEntry("E", null, Set.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§7.12 an entry lists each product once, and may have no categories")
    void entryShape() {
        assertThatThrownBy(() -> new CatalogEntry("ASPIRIN-300", null, Set.of(),
                        List.of(bayerAspirin.id(), ownBrandAspirin.id(), bayerAspirin.id())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("catalog entry ASPIRIN-300 lists a product twice");
        assertThat(new CatalogEntry("ASPIRIN-300", null, null, List.of(bayerAspirin.id())).categories()).isEmpty();
        assertThat(catalog.addEntry("ASPIRIN-300", null, null, bayerAspirin).categories()).isEmpty();
    }

    @Test
    @DisplayName("§7.11 removing a type removes an entry it leaves empty")
    void removeType() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        catalog.addProductType("ASPIRIN-300", ownBrandAspirin);

        catalog.removeProductType(bayerAspirin.id());
        assertThat(catalog.findEntry("ASPIRIN-300").orElseThrow().products()).containsExactly(ownBrandAspirin.id());
        assertThat(catalog.findProductTypeByProductIdentifier(bayerAspirin.id())).isEmpty();

        catalog.removeProductType(ownBrandAspirin.id());
        assertThat(catalog.findEntry("ASPIRIN-300")).isEmpty();

        assertThatThrownBy(() -> catalog.removeProductType(new ProductIdentifier("UNKNOWN")))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("UNKNOWN");
    }

    @Test
    @DisplayName("§7.11 finders by name and by category")
    void findersByNameAndCategory() {
        catalog.addEntry("ASPIRIN-300", null, Set.of("pharmacy", "pain relief"), bayerAspirin);
        catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        ProductType widget = type("WIDGET-1", "Widget", "2.50");
        catalog.addProductType(widget);

        assertThat(catalog.findProductTypeByName("ASPIRIN 300MG")).containsExactly(bayerAspirin, ownBrandAspirin);
        assertThat(catalog.findProductTypeByName("widget")).containsExactly(widget);
        assertThat(catalog.findProductTypeByCategory("pain relief")).containsExactly(bayerAspirin, ownBrandAspirin);
        assertThat(catalog.findProductTypeByCategory("hardware")).isEmpty();
    }

    @Test
    @DisplayName("§7.11 re-adding a type records its new version")
    void reAddRecordsNewVersion() {
        ProductType widget = type("WIDGET-1", "Widget", "2.50");
        CatalogEntry entry = catalog.addProductType(widget);
        ProductType repriced = type("WIDGET-1", "Widget", "2.75");

        assertThat(catalog.addProductType(repriced)).isEqualTo(entry);
        assertThat(catalog.findProductTypeByProductIdentifier(widget.id()).orElseThrow().prices())
                .containsExactly(new Price(gbp("2.75")));
        assertThat(catalog.findEntry("WIDGET-1")).contains(entry);

        ProductType repricedAgain = type("WIDGET-1", "Widget", "3.00");
        assertThat(catalog.addProductType("WIDGET-1", repricedAgain).products()).containsExactly(widget.id());
        assertThat(catalog.findProductTypeByProductIdentifier(widget.id()).orElseThrow().prices())
                .containsExactly(new Price(gbp("3.00")));
    }

    @Test
    @DisplayName("§7.12 a type in two entries leaves both when removed")
    void typeInTwoEntries() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        catalog.addEntry("BAYER", null, Set.of("brands"), bayerAspirin);

        ProductType widget = type("WIDGET-1", "Widget", "2.50");
        catalog.addProductType(widget);

        catalog.removeProductType(bayerAspirin.id());
        assertThat(catalog.findEntry("WIDGET-1").orElseThrow().products()).containsExactly(widget.id());
        assertThat(catalog.findEntry("BAYER")).isEmpty();
        assertThat(catalog.findEntry("ASPIRIN-300").orElseThrow().products()).containsExactly(ownBrandAspirin.id());
    }
}
