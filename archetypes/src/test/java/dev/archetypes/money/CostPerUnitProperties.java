package dev.archetypes.money;

import static dev.archetypes.money.MoneyTest.GBP;
import static dev.archetypes.quantity.Units.KILOGRAM;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import java.math.BigDecimal;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.BigRange;
import net.jqwik.api.constraints.Scale;

class CostPerUnitProperties {

    @Property
    void dividingThenCostingGivesTheMoneyBack(
            @ForAll @BigRange(min = "-1000000", max = "1000000") @Scale(4) BigDecimal amount,
            @ForAll @BigRange(min = "-10000", max = "10000") @Scale(4) BigDecimal kilos) {
        Assume.that(kilos.signum() != 0);
        Money money = new Money(amount, GBP);
        Quantity quantity = new Quantity(kilos, KILOGRAM);
        RoundingPolicy twentyPlaces = RoundingPolicy.round(20, 5);

        Money back = money.divide(quantity).costOf(quantity);

        assertThat(back.round(twentyPlaces)).isEqualTo(money.round(twentyPlaces));
    }
}
