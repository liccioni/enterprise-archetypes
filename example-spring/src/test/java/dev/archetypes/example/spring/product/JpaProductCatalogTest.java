package dev.archetypes.example.spring.product;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.product.ProductFixtures.gbp;
import static dev.archetypes.example.spring.product.ProductFixtures.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
import dev.archetypes.product.CatalogEntry;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.math.BigDecimal;
import java.time.Instant;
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
    JpaProductCatalog jpaCatalog;

    @Autowired
    TestEntityManager entityManager;

    final ProductType bayerAspirin = type("ASP-BAYER", "Aspirin 300mg", "3.00");
    final ProductType ownBrandAspirin = type("ASP-OWN", "aspirin 300mg", "0.50");

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void allProductTypesAreInTheOrderAdded() {
        catalog.addProductType(ownBrandAspirin);
        catalog.addProductType(bayerAspirin);
        flushAndClear();

        assertThat(jpaCatalog.allProductTypes()).containsExactly(ownBrandAspirin, bayerAspirin);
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

    static final Currency EUR = new CurrencyRegistry().currency("EUR");

    static ProductType sofa(String id, ProductFeatureType colour, List<Price> prices) {
        return new ProductType(new ProductIdentifier(id), "Sofa", null, List.of(colour), List.of(ProductFixtures.LEGS),
                prices);
    }

    @Test
    @DisplayName("§7.11 finding types by wanted features, in insertion order")
    void findByFeatures() {
        ProductType black = sofa("SOFA-BLACK", new ProductFeatureType("upholstery colour", null, Set.of("black")),
                List.of(new Price(gbp("499.00"))));
        ProductType any = sofa("SOFA-ANY", ProductFixtures.UPHOLSTERY, List.of(new Price(gbp("599.00"))));
        catalog.addProductType(any);
        catalog.addProductType(bayerAspirin);
        catalog.addProductType(black);
        catalog.addProductType(any);
        flushAndClear();

        ProductFeatureType blackOrRed = new ProductFeatureType("upholstery colour", null, Set.of("black", "red"));
        ProductFeatureType red = new ProductFeatureType("upholstery colour", null, Set.of("red"));
        ProductFeatureType birch = new ProductFeatureType("legs", null, Set.of("birch"));

        assertThat(catalog.findProductTypeByProductFeatureType(List.of(blackOrRed, birch))).containsExactly(any, black);
        assertThat(catalog.findProductTypeByProductFeatureType(Set.of(red))).containsExactly(any);
        assertThat(catalog.findProductTypeByProductFeatureType(List.of())).containsExactly(any, bayerAspirin, black);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureType(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.11 finding types by wanted features and a price range valid at a time")
    void findByFeaturesAndPrice() {
        Instant now = Instant.parse("2026-07-01T12:00:00Z");
        Price sale = new Price(gbp("399.00"), ValidityPeriod.between(
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z")), null);
        ProductType cheap = sofa("SOFA-CHEAP", ProductFixtures.UPHOLSTERY, List.of(new Price(gbp("450.00"))));
        ProductType dear = sofa("SOFA-DEAR", ProductFixtures.UPHOLSTERY, List.of(new Price(gbp("899.00")), sale));
        ProductType euro = sofa("SOFA-EURO", ProductFixtures.UPHOLSTERY,
                List.of(new Price(new Money(new BigDecimal("450.00"), EUR))));
        ProductType karlanda = ProductFixtures.karlanda();
        catalog.addProductType(cheap);
        catalog.addProductType(dear);
        catalog.addProductType(euro);
        catalog.addProductType(karlanda);
        flushAndClear();
        ProductFeatureType red = new ProductFeatureType("upholstery colour", null, Set.of("red"));

        assertThat(catalog.findProductTypeByProductFeatureTypeAndPrice(List.of(red), gbp("300.00"), gbp("450.00"), now))
                .as("the volume price's preconditions aren't evaluated").containsExactly(cheap, karlanda);
        assertThat(catalog.findProductTypeByProductFeatureTypeAndPrice(List.of(red), gbp("300.00"), gbp("420.00"),
                Instant.parse("2026-01-15T00:00:00Z"))).containsExactly(dear);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("2.00"), gbp("1.00"), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("1.00"), new Money(BigDecimal.TEN, EUR), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                null, gbp("1.00"), gbp("2.00"), now))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("1.00"), gbp("2.00"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.11 an empty catalog still checks the price range")
    void emptyCatalogChecksRange() {
        Instant now = Instant.parse("2026-07-01T12:00:00Z");
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("2.00"), gbp("1.00"), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("1.00"), new Money(BigDecimal.TEN, EUR), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
    }
}
