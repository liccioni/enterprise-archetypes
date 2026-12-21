package dev.archetypes.example.spring.product;

import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.product.ProductFixtures.gbp;
import static dev.archetypes.example.spring.product.ProductFixtures.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.product.CatalogEntry;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** The cases of the library's {@code ProductCatalogTest}, against the database, plus a round trip. */
@DataJpaTest
@Import({JpaProductCatalog.class, CurrencyRegistry.class})
class JpaProductCatalogTest {

    @Autowired
    ProductCatalog catalog;

    @Autowired
    TestEntityManager entityManager;

    final ProductType bayerAspirin = type("ASP-BAYER", "Aspirin 300mg", "3.00");
    final ProductType ownBrandAspirin = type("ASP-OWN", "aspirin 300mg", "0.50");

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void everyFieldSurvivesTheDatabase() {
        ProductType sofa = ProductFixtures.karlanda();
        catalog.addEntry("SOFAS", "sofas and settees", Set.of("furniture", "living room"), sofa);
        flushAndClear();

        ProductType back = catalog.findProductTypeByProductIdentifier(sofa.id()).orElseThrow();
        assertThat(back).isEqualTo(sofa);
        assertSameFields(back, sofa);
        assertThat(catalog.findEntry("SOFAS")).contains(
                new CatalogEntry("SOFAS", "sofas and settees", Set.of("furniture", "living room"), List.of(sofa.id())));
    }

    @Test
    @DisplayName("§7.12 adding a type makes an entry keyed by its product identifier")
    void addTypeMakesEntry() {
        ProductType widget = type("WIDGET-1", "Widget", "2.50");
        CatalogEntry entry = catalog.addProductType(widget);
        flushAndClear();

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
        flushAndClear();
        CatalogEntry entry = catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        flushAndClear();

        assertThat(entry.products()).containsExactly(bayerAspirin.id(), ownBrandAspirin.id());
        assertThat(catalog.findProductTypeByCatalogIdentifier("ASPIRIN-300"))
                .containsExactly(bayerAspirin, ownBrandAspirin);
        assertThat(catalog.findProductTypeByCatalogIdentifier("NOTHING")).isEmpty();
    }

    @Test
    @DisplayName("§7.12 catalog identifiers are unique")
    void uniqueCatalogIdentifiers() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        flushAndClear();

        assertThatThrownBy(() -> catalog.addEntry("ASPIRIN-300", null, Set.of(), ownBrandAspirin))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ASPIRIN-300");
        assertThatThrownBy(() -> catalog.addProductType("PARACETAMOL", ownBrandAspirin))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("PARACETAMOL");
        flushAndClear();
        assertThat(catalog.findProductTypeByProductIdentifier(ownBrandAspirin.id())).isEmpty();
    }

    @Test
    @DisplayName("§7.11 removing a type removes an entry it leaves empty")
    void removeType() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        flushAndClear();

        catalog.removeProductType(bayerAspirin.id());
        flushAndClear();
        assertThat(catalog.findEntry("ASPIRIN-300").orElseThrow().products()).containsExactly(ownBrandAspirin.id());
        assertThat(catalog.findProductTypeByProductIdentifier(bayerAspirin.id())).isEmpty();

        catalog.removeProductType(ownBrandAspirin.id());
        flushAndClear();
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
        flushAndClear();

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
        flushAndClear();
        ProductType repriced = type("WIDGET-1", "Widget", "2.75");

        assertThat(catalog.addProductType(repriced)).isEqualTo(entry);
        flushAndClear();
        assertThat(catalog.findProductTypeByProductIdentifier(widget.id()).orElseThrow().prices())
                .containsExactly(new Price(gbp("2.75")));
        assertThat(catalog.findEntry("WIDGET-1")).contains(entry);
    }

    @Test
    @DisplayName("§7.11 re-adding a type to an entry that lists it records its new version, listed once")
    void reAddToEntryRecordsNewVersion() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        flushAndClear();
        ProductType repriced = type("ASP-BAYER", "Aspirin 300mg", "3.25");

        CatalogEntry entry = catalog.addProductType("ASPIRIN-300", repriced);
        flushAndClear();

        assertThat(entry.products()).containsExactly(bayerAspirin.id());
        assertThat(catalog.findEntry("ASPIRIN-300").orElseThrow().products()).containsExactly(bayerAspirin.id());
        assertThat(catalog.findProductTypeByProductIdentifier(bayerAspirin.id()).orElseThrow().prices())
                .containsExactly(new Price(gbp("3.25")));
    }

    @Test
    @DisplayName("§7.12 a type in two entries leaves both when removed")
    void typeInTwoEntries() {
        catalog.addEntry("ASPIRIN-300", null, Set.of(), bayerAspirin);
        catalog.addProductType("ASPIRIN-300", ownBrandAspirin);
        catalog.addEntry("BAYER", null, Set.of("brands"), bayerAspirin);
        flushAndClear();

        catalog.removeProductType(bayerAspirin.id());
        flushAndClear();
        assertThat(catalog.findEntry("BAYER")).isEmpty();
        assertThat(catalog.findEntry("ASPIRIN-300").orElseThrow().products()).containsExactly(ownBrandAspirin.id());
    }
}
