package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.EUR;
import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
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

    static final ProductFeatureType UPHOLSTERY =
            new ProductFeatureType("upholstery colour", null, Set.of("sand", "black", "red"));
    static final ProductFeatureType LEGS = new ProductFeatureType("legs", null, Set.of("birch", "aluminum"));

    static ProductType sofa(String id, ProductFeatureType colour, List<Price> prices) {
        return new ProductType(new ProductIdentifier(id), "Sofa", null, List.of(colour), List.of(LEGS), prices);
    }

    @Test
    @DisplayName("§7.11 finding types by wanted features, in insertion order")
    void findByFeatures() {
        ProductType black = sofa("SOFA-BLACK", new ProductFeatureType("upholstery colour", null, Set.of("black")),
                List.of(new Price(gbp("499.00"))));
        ProductType any = sofa("SOFA-ANY", UPHOLSTERY, List.of(new Price(gbp("599.00"))));
        catalog.addProductType(black);
        catalog.addProductType(bayerAspirin);
        catalog.addProductType(any);

        ProductFeatureType blackOrRed = new ProductFeatureType("upholstery colour", null, Set.of("black", "red"));
        ProductFeatureType red = new ProductFeatureType("upholstery colour", null, Set.of("red"));
        ProductFeatureType birch = new ProductFeatureType("legs", null, Set.of("birch"));

        assertThat(catalog.findProductTypeByProductFeatureType(List.of(blackOrRed, birch))).containsExactly(black, any);
        assertThat(catalog.findProductTypeByProductFeatureType(Set.of(red))).containsExactly(any);
        assertThat(catalog.findProductTypeByProductFeatureType(List.of())).containsExactly(black, bayerAspirin, any);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureType(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureType(Arrays.asList(red, null)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("wanted");
        ProductFeatureType sand = new ProductFeatureType("upholstery colour", null, Set.of("sand"));
        assertThat(catalog.findProductTypeByProductFeatureType(List.of(red, sand))).as("same name, both required")
                .containsExactly(any);
        assertThat(catalog.findProductTypeByProductFeatureType(List.of(blackOrRed, new ProductFeatureType(
                "upholstery colour", null, Set.of("black"))))).containsExactly(black, any);
    }

    @Test
    @DisplayName("§7.11 finding types by wanted features and a price range valid at a time")
    void findByFeaturesAndPrice() {
        Instant now = Instant.parse("2026-07-01T12:00:00Z");
        Price sale = new Price(gbp("399.00"), ValidityPeriod.between(
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z")), null);
        ProductType cheap = sofa("SOFA-CHEAP", UPHOLSTERY, List.of(new Price(gbp("450.00"))));
        ProductType dear = sofa("SOFA-DEAR", UPHOLSTERY, List.of(new Price(gbp("899.00")), sale));
        ProductType euro = sofa("SOFA-EURO", UPHOLSTERY, List.of(new Price(new Money(new BigDecimal("450.00"), EUR))));
        catalog.addProductType(cheap);
        catalog.addProductType(dear);
        catalog.addProductType(euro);
        catalog.addProductType(bayerAspirin);
        ProductType volume = sofa("SOFA-VOLUME", UPHOLSTERY, List.of(new Price(gbp("899.00")),
                new Price(gbp("420.00"), ValidityPeriod.ALWAYS, PriceTest.VOLUME)));
        catalog.addProductType(volume);
        ProductFeatureType red = new ProductFeatureType("upholstery colour", null, Set.of("red"));

        assertThat(catalog.findProductTypeByProductFeatureTypeAndPrice(List.of(red), gbp("300.00"), gbp("500.00"), now))
                .as("the volume price's preconditions aren't evaluated").containsExactly(cheap, volume);
        assertThat(catalog.findProductTypeByProductFeatureTypeAndPrice(List.of(red), gbp("300.00"), gbp("500.00"),
                Instant.parse("2026-01-15T00:00:00Z"))).containsExactly(cheap, dear, volume);
        assertThat(catalog.findProductTypeByProductFeatureTypeAndPrice(List.of(), gbp("0.00"), gbp("1000.00"), now))
                .containsExactly(cheap, dear, bayerAspirin, volume);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("2.00"), gbp("1.00"), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("1.00"), new Money(BigDecimal.TEN, EUR), now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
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
                null, gbp("1.00"), gbp("2.00"), now))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> catalog.findProductTypeByProductFeatureTypeAndPrice(
                List.of(), gbp("1.00"), gbp("2.00"), null))
                .isInstanceOf(NullPointerException.class);
    }
}
