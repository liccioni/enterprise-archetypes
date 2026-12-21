package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.EUR;
import static dev.archetypes.product.PriceTest.NOW;
import static dev.archetypes.product.PriceTest.VOLUME;
import static dev.archetypes.product.PriceTest.gbp;
import static dev.archetypes.product.PriceTest.ordering;
import static dev.archetypes.product.ProductFeatureTest.LEGS;
import static dev.archetypes.product.ProductFeatureTest.UPHOLSTERY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import java.math.BigDecimal;
import dev.archetypes.rule.RuleContext;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductTypeTest {

    static final Price LIST = new Price(gbp("2.50"));
    static final Price VOLUME_PRICE = new Price(gbp("2.25"), ValidityPeriod.ALWAYS, VOLUME);

    static ProductType widget(String id, List<Price> prices) {
        return new ProductType(new ProductIdentifier(id), "Widget", null, List.of(), List.of(), prices);
    }

    @Test
    @DisplayName("§7.6 a product type has an identifier, a name and at least one price")
    void needsIdentifierNameAndPrice() {
        assertThatThrownBy(() -> widget("W-1", List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> widget("W-1", List.of(LIST, new Price(new Money(BigDecimal.ONE, EUR)))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currenc");
        assertThatThrownBy(() -> new ProductType(null, "Widget", null, List.of(), List.of(), List.of(LIST)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ProductType(
                        new ProductIdentifier("W-1"), " ", null, List.of(), List.of(), List.of(LIST)))
                .isInstanceOf(IllegalArgumentException.class);
        ProductType nullLists = new ProductType(new ProductIdentifier("W-1"), "Widget", null, null, null, List.of(LIST));
        assertThat(nullLists.mandatoryFeatures()).isEmpty();
        assertThat(nullLists.optionalFeatures()).isEmpty();
    }

    @Test
    @DisplayName("§7.8 a product type is identified by its identifier, not its name")
    void identityByIdentifier() {
        assertThat(widget("W-1", List.of(LIST))).isNotEqualTo(widget("W-2", List.of(LIST)));
        assertThat(widget("W-1", List.of(LIST))).isNotEqualTo(new ProductIdentifier("W-1"));
        assertThat(widget("W-1", List.of(LIST))).isEqualTo(widget("W-1", List.of(VOLUME_PRICE)));
        assertThat(widget("W-1", List.of(LIST)).hashCode()).isEqualTo(widget("W-1", List.of(VOLUME_PRICE)).hashCode());
    }

    @Test
    @DisplayName("§7.10 feature names are unique within a type")
    void uniqueFeatureNames() {
        ProductFeatureType otherLegs = new ProductFeatureType("legs", null, Set.of("oak"));
        assertThatThrownBy(() -> new ProductType(new ProductIdentifier("SOFA"), "Karlanda", null,
                        List.of(LEGS), List.of(otherLegs), List.of(LIST)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("legs");
        ProductType sofa = new ProductType(new ProductIdentifier("SOFA"), "Karlanda", null,
                List.of(UPHOLSTERY), List.of(LEGS), List.of(LIST));
        assertThat(sofa.featureType("legs")).contains(LEGS);
        assertThat(sofa.featureType("cushions")).isEmpty();
    }

    @Test
    @DisplayName("§7.22 a type offers the prices whose preconditions hold")
    void pricesFor() {
        ProductType widget = widget("W-1", List.of(LIST, VOLUME_PRICE));
        assertThat(widget.pricesFor(ordering(12), NOW)).containsExactly(VOLUME_PRICE, LIST);
        assertThat(widget.pricesFor(ordering(3), NOW)).containsExactly(LIST);
        assertThatThrownBy(() -> widget.pricesFor(RuleContext.named("no quantity"), NOW))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("quantityOrdered");
    }
}
