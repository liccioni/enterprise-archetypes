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
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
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

    static ProductType sofa() {
        return new ProductType(new ProductIdentifier("SOFA"), "Sofa", null, List.of(UPHOLSTERY), List.of(LEGS),
                List.of(LIST));
    }

    @Test
    @DisplayName("§7.11 a type offers wanted features when each shares a name and at least one value with its own")
    void offersWantedFeatures() {
        ProductType sofa = sofa();
        ProductFeatureType redOrGreen = new ProductFeatureType("upholstery colour", "any", Set.of("red", "green"));
        ProductFeatureType green = new ProductFeatureType("upholstery colour", null, Set.of("green"));
        ProductFeatureType birch = new ProductFeatureType("legs", null, Set.of("birch"));
        ProductFeatureType size = new ProductFeatureType("size", null, Set.of("large"));

        assertThat(sofa.offers(List.of())).isTrue();
        assertThat(sofa.offers(List.of(redOrGreen))).isTrue();
        assertThat(sofa.offers(List.of(birch))).as("optional features count").isTrue();
        assertThat(sofa.offers(List.of(redOrGreen, birch))).isTrue();
        assertThat(sofa.offers(List.of(green))).isFalse();
        assertThat(sofa.offers(List.of(redOrGreen, size))).isFalse();
        assertThatThrownBy(() -> sofa.offers(null)).isInstanceOf(NullPointerException.class);
    }

    static PriceRange range(String minimum, String maximum) {
        return new PriceRange(gbp(minimum), gbp(maximum));
    }

    @Test
    @DisplayName("§7.11 a type is in a price range if any price valid then lies between the inclusive ends")
    void priceInRange() {
        Price expired = new Price(gbp("1.00"), ValidityPeriod.between(
                Instant.parse("2025-01-01T00:00:00Z"), Instant.parse("2026-01-01T00:00:00Z")), null);
        ProductType widget = widget("W-1", List.of(LIST, VOLUME_PRICE, expired));

        assertThat(widget.hasPriceIn(range("2.25", "2.25"), NOW)).as("inclusive, preconditions ignored").isTrue();
        assertThat(widget.hasPriceIn(range("2.50", "3.00"), NOW)).isTrue();
        assertThat(widget.hasPriceIn(range("2.30", "2.40"), NOW)).isFalse();
        assertThat(widget.hasPriceIn(range("0.50", "1.50"), NOW)).as("expired price").isFalse();
        assertThat(widget.hasPriceIn(range("0.50", "1.50"), Instant.parse("2025-06-01T00:00:00Z"))).isTrue();
        assertThat(widget.hasPriceIn(new PriceRange(new Money(BigDecimal.ZERO, EUR), new Money(BigDecimal.TEN, EUR)),
                NOW)).as("another currency").isFalse();
        assertThatThrownBy(() -> widget.hasPriceIn(null, NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> widget.hasPriceIn(range("1.00", "2.00"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.11 a price range needs both ends in one currency, minimum first")
    void priceRangeEnds() {
        assertThat(range("2.00", "3.00").contains(gbp("2.00"))).isTrue();
        assertThat(range("2.00", "3.00").contains(gbp("3.00"))).isTrue();
        assertThat(range("2.00", "3.00").contains(gbp("1.99"))).isFalse();
        assertThat(range("2.00", "3.00").contains(gbp("3.01"))).isFalse();
        assertThat(range("2.00", "3.00").contains(new Money(new BigDecimal("2.50"), EUR))).isFalse();
        assertThatThrownBy(() -> range("3.00", "2.00"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> new PriceRange(gbp("1.00"), new Money(BigDecimal.TEN, EUR)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("§7.11");
        assertThatThrownBy(() -> new PriceRange(null, gbp("2.00"))).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PriceRange(gbp("1.00"), null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> range("1.00", "2.00").contains(null)).isInstanceOf(NullPointerException.class);
    }
}
