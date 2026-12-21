package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.EUR;
import static dev.archetypes.product.PriceTest.MANAGER;
import static dev.archetypes.product.PriceTest.gbp;
import static dev.archetypes.product.ProductFeatureTest.LEGS;
import static dev.archetypes.product.ProductFeatureTest.UPHOLSTERY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductInstanceTest {

    static final Price LIST = new Price(gbp("899"));
    static final ProductType SOFA = new ProductType(new ProductIdentifier("KARLANDA"), "Karlanda", "three-seat sofa",
            List.of(UPHOLSTERY, LEGS), List.of(), List.of(LIST));
    static final ProductFeatureType CUSHIONS = new ProductFeatureType("cushions", null, Set.of("2", "4"));

    static List<ProductFeatureInstance> blackAluminum() {
        return List.of(new ProductFeatureInstance(UPHOLSTERY, "black"), new ProductFeatureInstance(LEGS, "aluminum"));
    }

    @Test
    @DisplayName("§7.10 an instance carries a value for every mandatory feature")
    void mandatoryFeatures() {
        ProductInstance sofa = new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null);
        assertThat(sofa.features()).hasSize(2);
        assertThat(sofa.salePrice()).isNull();

        assertThatThrownBy(() -> new ProductInstance(null, SOFA,
                        List.of(new ProductFeatureInstance(UPHOLSTERY, "black")), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("legs");
        assertThatThrownBy(() -> new ProductInstance(null, SOFA, List.of(new ProductFeatureInstance(UPHOLSTERY, "black"),
                        new ProductFeatureInstance(LEGS, "birch"), new ProductFeatureInstance(CUSHIONS, "2")), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cushions");
        assertThatThrownBy(() -> new ProductInstance(null, SOFA, List.of(new ProductFeatureInstance(UPHOLSTERY, "black"),
                        new ProductFeatureInstance(LEGS, "birch"), new ProductFeatureInstance(LEGS, "aluminum")), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("legs");
    }

    @Test
    @DisplayName("§7.10 an optional feature may be left out, a lookalike feature is refused")
    void optionalAndLookalikeFeatures() {
        ProductType sofaWithCushions = new ProductType(new ProductIdentifier("KARLANDA-C"), "Karlanda", null,
                List.of(UPHOLSTERY), List.of(CUSHIONS), List.of(LIST));
        assertThat(new ProductInstance(null, sofaWithCushions,
                List.of(new ProductFeatureInstance(UPHOLSTERY, "red")), null).features()).hasSize(1);
        assertThat(new ProductInstance(null, sofaWithCushions, List.of(new ProductFeatureInstance(UPHOLSTERY, "red"),
                new ProductFeatureInstance(CUSHIONS, "4")), null).features()).hasSize(2);

        ProductFeatureType otherCushions = new ProductFeatureType("cushions", null, Set.of("2", "4", "6"));
        assertThatThrownBy(() -> new ProductInstance(null, sofaWithCushions, List.of(
                        new ProductFeatureInstance(UPHOLSTERY, "red"), new ProductFeatureInstance(otherCushions, "6")),
                        null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cushions");
    }

    @Test
    @DisplayName("§7.22 an instance is sold at an agreed or an arbitrary price")
    void soldAt() {
        ProductInstance sofa = new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null);

        ProductInstance sold = sofa.soldAt(LIST);
        assertThat(sold.salePrice()).isEqualTo(LIST);
        assertThat(sofa.salePrice()).isNull();

        ArbitraryPrice shopSoiled = new ArbitraryPrice(gbp("300"), "shop-soiled", List.of(MANAGER));
        assertThat(sofa.soldAt(shopSoiled).salePrice()).isEqualTo(shopSoiled);

        assertThatThrownBy(() -> sofa.soldAt(new Price(gbp("1"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sofa.soldAt(new ArbitraryPrice(new Money(BigDecimal.TEN, EUR), "euro", List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sofa.soldAt(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.9 serial numbers are optional")
    void serialNumbersOptional() {
        ProductInstance unnumbered = new ProductInstance(null, SOFA, blackAluminum(), null);
        assertThat(unnumbered.serialNumber()).isNull();
        assertThat(unnumbered).isEqualTo(new ProductInstance(null, SOFA, blackAluminum(), null));

        ProductInstance one = new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null);
        assertThat(one).isEqualTo(one.soldAt(LIST));
        assertThat(one).isNotEqualTo(new ProductInstance(new SerialNumber("SN-2"), SOFA, blackAluminum(), null));
        assertThat(one).isNotEqualTo(unnumbered);
        assertThat(one.hashCode()).isEqualTo(one.soldAt(LIST).hashCode());
    }

    @Test
    @DisplayName("§7.9 an unnumbered instance is a value: equal by type, features, sale price and batch")
    void unnumberedValueEquality() {
        ProductInstance sofa = new ProductInstance(null, SOFA, blackAluminum(), null);
        ProductType otherSofa = new ProductType(new ProductIdentifier("KARLANDA-2"), "Karlanda", null,
                List.of(UPHOLSTERY, LEGS), List.of(), List.of(LIST));

        assertThat(sofa).hasSameHashCodeAs(new ProductInstance(null, SOFA, blackAluminum(), null));
        assertThat(sofa)
                .isNotEqualTo(new ProductInstance(null, otherSofa, blackAluminum(), null))
                .isNotEqualTo(new ProductInstance(null, SOFA, List.of(new ProductFeatureInstance(UPHOLSTERY, "red"),
                        new ProductFeatureInstance(LEGS, "aluminum")), null))
                .isNotEqualTo(sofa.soldAt(LIST))
                .isNotEqualTo(new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null))
                .isNotEqualTo(SOFA);
        assertThat(sofa.soldAt(LIST)).isEqualTo(new ProductInstance(null, SOFA, blackAluminum(), LIST));
    }

    @Test
    @DisplayName("§7.9 an instance may say which batch of its type it came from")
    void batch() {
        Batch sofas = Batch.of(new BatchIdentifier("B-7"), SOFA.id(), 40);
        ProductInstance sofa = new ProductInstance(null, SOFA, blackAluminum(), null, sofas);

        assertThat(sofa.batch()).isEqualTo(sofas);
        assertThat(sofa.soldAt(LIST).batch()).isEqualTo(sofas);
        assertThat(new ProductInstance(null, SOFA, blackAluminum(), null).batch()).isNull();
    }

    @Test
    @DisplayName("§7.9 an instance can't come from a batch of another product type")
    void batchOfAnotherType() {
        Batch widgets = Batch.of(new BatchIdentifier("B-7"), new ProductIdentifier("WIDGET-1"), 40);

        assertThatThrownBy(() -> new ProductInstance(null, SOFA, blackAluminum(), null, widgets))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.9")
                .hasMessageContaining("WIDGET-1")
                .hasMessageContaining("KARLANDA");
    }

    @Test
    @DisplayName("§7.9 unnumbered instances from different batches aren't equal")
    void batchInValueEquality() {
        Batch first = Batch.of(new BatchIdentifier("B-7"), SOFA.id(), 40);
        Batch second = Batch.of(new BatchIdentifier("B-8"), SOFA.id(), 40);

        assertThat(new ProductInstance(null, SOFA, blackAluminum(), null, first))
                .isEqualTo(new ProductInstance(null, SOFA, blackAluminum(), null, first))
                .isNotEqualTo(new ProductInstance(null, SOFA, blackAluminum(), null, second))
                .isNotEqualTo(new ProductInstance(null, SOFA, blackAluminum(), null));
        assertThat(new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null, first))
                .isEqualTo(new ProductInstance(new SerialNumber("SN-1"), SOFA, blackAluminum(), null, second));
    }

    @Test
    @DisplayName("§7.10 unnumbered instances with the same feature values are equal whatever order they're listed in")
    void featureOrderDoesNotMatter() {
        List<ProductFeatureInstance> reversed = blackAluminum().reversed();
        ProductInstance listed = new ProductInstance(null, SOFA, blackAluminum(), null);
        ProductInstance reordered = new ProductInstance(null, SOFA, reversed, null);

        assertThat(listed).isEqualTo(reordered).hasSameHashCodeAs(reordered);
        assertThat(reordered.features()).isEqualTo(reversed);
    }
}
