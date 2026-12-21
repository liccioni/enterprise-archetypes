package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.BOB_RECEIVER;
import static dev.archetypes.order.Fixtures.VAT;
import static dev.archetypes.order.Fixtures.WIDGET;
import static dev.archetypes.order.Fixtures.ZERO_VAT;
import static dev.archetypes.order.Fixtures.eur;
import static dev.archetypes.order.Fixtures.gbp;
import static dev.archetypes.order.Fixtures.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.money.Money;
import dev.archetypes.product.SerialNumber;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderLineTest {

    private static OrderLine line(int number, SerialNumber serial, List<TaxOnLine> taxes, List<ChargeLine> charges) {
        return new OrderLine(id(1), WIDGET, serial, "Widget", null, number, gbp("100"), null, BOB_RECEIVER, taxes,
                charges);
    }

    private static ChargeLine packaging(int sequence, Money amount) {
        return new ChargeLine(id(sequence), amount, "Packaging", null, List.of(VAT));
    }

    @Test
    @DisplayName("§9.9 tax is a percentage of the amount it's on")
    void taxIsAPercentage() {
        assertThat(VAT.calculateTax(gbp("100"))).isEqualTo(gbp("17.50"));
        assertThat(ZERO_VAT.calculateTax(gbp("100"))).isEqualTo(gbp("0"));
        assertThatThrownBy(() -> new TaxOnLine("VAT", new BigDecimal("-1"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TaxOnLine(" ", BigDecimal.ONE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TaxOnLine("VAT", null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("taxationRate");
    }

    @Test
    @DisplayName("§9.5 identical items share a line, tracked items get one each")
    void identicalAndTrackedItems() {
        OrderLine five = line(5, null, List.of(VAT), List.of());
        OrderLine tracked = line(1, new SerialNumber("SN-1"), List.of(VAT), List.of());

        assertThat(five.numberOrdered()).isEqualTo(5);
        assertThat(five.serialNumber()).isNull();
        assertThat(five.value()).isEqualTo(gbp("500"));
        assertThat(tracked.serialNumber()).isEqualTo(new SerialNumber("SN-1"));
        assertThat(five.withNumberOrdered(6).numberOrdered()).isEqualTo(6);
        assertThatThrownBy(() -> line(2, new SerialNumber("SN-1"), List.of(VAT), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(0, null, List.of(VAT), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tracked.withNumberOrdered(2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderLine(id(1), null, null, "Widget", null, 1, gbp("1"), null, null,
                List.of(VAT), List.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("productType");
    }

    @Test
    @DisplayName("§9.9 every line and charge carries a tax, even a zero one")
    void taxesMandatory() {
        assertThat(line(1, null, List.of(ZERO_VAT), List.of()).total()).isEqualTo(gbp("100"));
        assertThatThrownBy(() -> line(1, null, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChargeLine(id(2), gbp("5"), "Packaging", null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.8 a line can carry its own charges")
    void lineCharges() {
        ChargeLine charge = packaging(2, gbp("5"));
        OrderLine line = line(1, null, List.of(VAT), List.of(charge));

        assertThat(charge.taxTotal()).isEqualTo(gbp("0.875"));
        assertThat(line.total()).isEqualTo(gbp("123.375"));
        assertThat(line.total()).isEqualTo(gbp("100").add(gbp("17.50")).add(gbp("5")).add(gbp("0.875")));
    }

    @Test
    @DisplayName("§9.8 a line's charges use identifiers distinct from the line")
    void chargeIdentifiers() {
        assertThatThrownBy(() -> line(1, null, List.of(VAT), List.of(packaging(1, gbp("5")))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(1, null, List.of(VAT), List.of(packaging(2, gbp("5")), packaging(2, gbp("1")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.3 a line's amounts are in one currency")
    void oneCurrency() {
        assertThatThrownBy(() -> line(1, null, List.of(VAT), List.of(packaging(2, eur("5")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§9.5 line identifiers are sequence numbers")
    void identifiers() {
        assertThat(OrderLineIdentifier.of(3).identifier()).isEqualTo("3");
        assertThatThrownBy(() -> OrderLineIdentifier.of(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderLineIdentifier("a b")).isInstanceOf(IllegalArgumentException.class);
        assertThat(OrderIdentifier.random()).isNotEqualTo(OrderIdentifier.random());
    }

    @Test
    @DisplayName("§9.3 order identifiers are letters, digits and hyphens")
    void orderIdentifiers() {
        assertThat(new OrderIdentifier("SO-2026-1").identifier()).isEqualTo("SO-2026-1");
        assertThatThrownBy(() -> new OrderIdentifier("so/1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("identifier must be letters, digits and hyphens: so/1");
    }
}
