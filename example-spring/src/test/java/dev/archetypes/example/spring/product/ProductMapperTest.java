package dev.archetypes.example.spring.product;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.product.CatalogEntry;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ProductMapperTest {

    private final CurrencyRegistry currencies = new CurrencyRegistry();

    @Test
    void theKarlandaSofaRoundTrips() {
        ProductType sofa = ProductFixtures.karlanda();

        ProductType back = ProductMapper.toProductType(ProductMapper.toEntity(sofa, currencies), currencies);

        assertThat(back).isEqualTo(sofa);
        assertSameFields(back, sofa);
        assertThat(back.prices()).containsExactlyElementsOf(sofa.prices());
    }

    @Test
    void aTypeWithNoFeaturesOrDescriptionRoundTrips() {
        ProductType widget = ProductFixtures.type("WIDGET-1", "Widget", "2.50");

        ProductType back = ProductMapper.toProductType(ProductMapper.toEntity(widget, currencies), currencies);

        assertSameFields(back, widget);
    }

    @Test
    void aCatalogEntryRoundTrips() {
        CatalogEntry entry = new CatalogEntry("ASPIRIN-300", "generic aspirin", Set.of("pharmacy", "pain relief"),
                List.of(new ProductIdentifier("ASP-BAYER"), new ProductIdentifier("ASP-OWN")));

        CatalogEntry back = ProductMapper.toCatalogEntry(ProductMapper.toEntity(entry));

        assertThat(back).isEqualTo(entry);
    }
}
