package dev.archetypes.product;

import static dev.archetypes.product.MeasuredProductTypeTest.PER_SQUARE_METRE;
import static dev.archetypes.product.MeasuredProductTypeTest.SQUARE_FOOT;
import static dev.archetypes.product.MeasuredProductTypeTest.SQUARE_METRE;
import static dev.archetypes.product.MeasuredProductTypeTest.measuredFlooring;
import static dev.archetypes.product.MeasuredProductTypeTest.oakFlooring;
import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.StandardConversion;
import dev.archetypes.quantity.UnitConverter;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MeasuredProductInstanceTest {

    static final UnitConverter FEET_TO_METRES = new UnitConverter(
            List.of(new StandardConversion(SQUARE_FOOT, SQUARE_METRE, new BigDecimal("0.09290304"))));

    static ProductInstance flooringInstance() {
        return new ProductInstance(null, oakFlooring(), List.of(), null);
    }

    static Quantity squareMetres(String amount) {
        return new Quantity(new BigDecimal(amount), SQUARE_METRE);
    }

    @Test
    @DisplayName("§7.24 a measured product instance is a quantity of a measured product type")
    void quantityOfType() {
        MeasuredProductInstance floor =
                new MeasuredProductInstance(measuredFlooring(), flooringInstance(), squareMetres("25"));

        assertThat(floor.type()).isEqualTo(measuredFlooring());
        assertThat(floor.instance()).isEqualTo(flooringInstance());
        assertThat(floor.quantity()).isEqualTo(squareMetres("25"));
    }

    @Test
    @DisplayName("§7.24 the quantity is more than zero and in one of the type's possible metrics")
    void quantityRules() {
        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), flooringInstance(), squareMetres("0")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24");
        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), flooringInstance(),
                        squareMetres("-1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24");
        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), flooringInstance(),
                        new Quantity(BigDecimal.ONE, Units.KILOGRAM)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24")
                .hasMessageContaining("FLOOR-OAK").hasMessageContaining("kilogram");
    }

    @Test
    @DisplayName("§7.24 the instance is of the measured type")
    void instanceOfType() {
        ProductType carpet = new ProductType(new ProductIdentifier("CARPET"), "Carpet", null, List.of(), List.of(),
                List.of(PER_SQUARE_METRE));
        ProductInstance carpetInstance = new ProductInstance(null, carpet, List.of(), null);

        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), carpetInstance, squareMetres("3")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24")
                .hasMessageContaining("CARPET").hasMessageContaining("FLOOR-OAK");
    }

    @Test
    @DisplayName("§7.24 a measured product instance needs a type, an instance and a quantity")
    void requiredFields() {
        assertThatThrownBy(() -> new MeasuredProductInstance(null, flooringInstance(), squareMetres("1")))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("type");
        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), null, squareMetres("1")))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("instance");
        assertThatThrownBy(() -> new MeasuredProductInstance(measuredFlooring(), flooringInstance(), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("§7.24 in the preferred metric the cost is the price times the amount")
    void costInPreferredMetric() {
        MeasuredProductInstance floor =
                new MeasuredProductInstance(measuredFlooring(), flooringInstance(), squareMetres("2.5"));

        assertThat(floor.cost(PER_SQUARE_METRE, FEET_TO_METRES)).isEqualTo(gbp("30.00"));
    }

    @Test
    @DisplayName("§7.24 in another metric the quantity is converted to the preferred one first")
    void costInOtherMetric() {
        MeasuredProductInstance floor = new MeasuredProductInstance(
                measuredFlooring(), flooringInstance(), new Quantity(new BigDecimal("100"), SQUARE_FOOT));

        assertThat(floor.cost(PER_SQUARE_METRE, FEET_TO_METRES)).isEqualTo(gbp("111.48364800"));
    }

    @Test
    @DisplayName("§7.24 a missing conversion to the preferred metric fails loudly")
    void missingConversion() {
        MeasuredProductInstance floor = new MeasuredProductInstance(
                measuredFlooring(), flooringInstance(), new Quantity(new BigDecimal("100"), SQUARE_FOOT));
        UnitConverter metresOnly = new UnitConverter(
                List.of(new StandardConversion(SQUARE_METRE, SQUARE_FOOT, new BigDecimal("10.7639"))));

        assertThatThrownBy(() -> floor.cost(PER_SQUARE_METRE, metresOnly)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> floor.cost(PER_SQUARE_METRE, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("converter");
        assertThatThrownBy(() -> floor.cost(new Price(gbp("1.00")), FEET_TO_METRES))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.24");
    }
}
