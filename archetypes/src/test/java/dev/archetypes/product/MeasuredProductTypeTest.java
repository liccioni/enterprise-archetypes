package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.CostPerUnit;
import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.Unit;
import dev.archetypes.quantity.Units;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MeasuredProductTypeTest {

    static final Unit SQUARE_METRE = Units.METER.times(Units.METER);
    // A stand-in metric for the tests, not a dimensionally correct unit of area.
    static final Unit SQUARE_FOOT = new BaseUnit("square foot", "ft²", null, null);
    static final Price PER_SQUARE_METRE = new Price(gbp("12.00"));

    static ProductType oakFlooring() {
        return new ProductType(new ProductIdentifier("FLOOR-OAK"), "Oak flooring", null, List.of(), List.of(),
                List.of(PER_SQUARE_METRE));
    }

    static MeasuredProductType measuredFlooring() {
        return new MeasuredProductType(oakFlooring(), SQUARE_METRE, Set.of(SQUARE_METRE, SQUARE_FOOT));
    }

    @Test
    @DisplayName("§7.24 a measured product type names its preferred metric and the metrics it may be measured in")
    void metrics() {
        MeasuredProductType flooring = measuredFlooring();

        assertThat(flooring.type()).isEqualTo(oakFlooring());
        assertThat(flooring.preferredMetric()).isEqualTo(SQUARE_METRE);
        assertThat(flooring.possibleMetrics()).containsExactlyInAnyOrder(SQUARE_METRE, SQUARE_FOOT);
    }

    @Test
    @DisplayName("§7.24 the preferred metric is one of the possible ones, added if the caller leaves it out")
    void preferredIsPossible() {
        assertThat(new MeasuredProductType(oakFlooring(), SQUARE_METRE, Set.of(SQUARE_FOOT)).possibleMetrics())
                .containsExactlyInAnyOrder(SQUARE_METRE, SQUARE_FOOT);
        assertThat(new MeasuredProductType(oakFlooring(), SQUARE_METRE, Set.of()).possibleMetrics())
                .containsExactly(SQUARE_METRE);
    }

    @Test
    @DisplayName("§7.24 a measured product type needs a type, a preferred metric and possible metrics, and keeps its "
            + "own copy of them")
    void requiredFields() {
        assertThatThrownBy(() -> new MeasuredProductType(null, SQUARE_METRE, Set.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("type");
        assertThatThrownBy(() -> new MeasuredProductType(oakFlooring(), null, Set.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("preferredMetric");
        assertThatThrownBy(() -> new MeasuredProductType(oakFlooring(), SQUARE_METRE, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("possibleMetrics");

        Set<Unit> metrics = new HashSet<>(Set.of(SQUARE_FOOT));
        MeasuredProductType flooring = new MeasuredProductType(oakFlooring(), SQUARE_METRE, metrics);
        metrics.clear();
        assertThat(flooring.possibleMetrics()).containsExactlyInAnyOrder(SQUARE_METRE, SQUARE_FOOT);
    }

    @Test
    @DisplayName("§7.24 a catalog price of a measured type is the cost of one preferred unit")
    void costPerUnit() {
        assertThat(measuredFlooring().costPerUnit(PER_SQUARE_METRE))
                .isEqualTo(new CostPerUnit(gbp("12.00"), SQUARE_METRE));
    }

    @Test
    @DisplayName("§7.24 only a price the type offers gives its cost per unit")
    void costPerUnitNeedsOfferedPrice() {
        assertThatThrownBy(() -> measuredFlooring().costPerUnit(new Price(gbp("9.99"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24")
                .hasMessageContaining("FLOOR-OAK");
        assertThatThrownBy(() -> measuredFlooring().costPerUnit(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("price");
    }
}
