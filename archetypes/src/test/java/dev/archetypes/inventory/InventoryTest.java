package dev.archetypes.inventory;

import static dev.archetypes.inventory.Fixtures.T1;
import static dev.archetypes.inventory.Fixtures.T2;
import static dev.archetypes.inventory.Fixtures.WIDGET;
import static dev.archetypes.inventory.Fixtures.WINE;
import static dev.archetypes.inventory.Fixtures.instance;
import static dev.archetypes.inventory.Fixtures.stock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleSet;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InventoryTest {

    private static final RuleSet ADULTS = RuleSet.of("adults", Rule.builder("adult").proposition("adult").build());

    private final Inventory inventory = new InMemoryInventory();

    @Test
    @DisplayName("§8.4 an entry holds the instances of one product type")
    void entryHoldsInstances() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, null));
        List<ProductInstance> later = stock(inventory, WIDGET, 11, 10, T2);
        List<ProductInstance> earlier = stock(inventory, WIDGET, 1, 10, T1);
        stock(inventory, WINE, 1, 3, T1);

        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(20);
        assertThat(inventory.numberReserved(WIDGET.id())).isZero();
        assertThat(inventory.productInstances(WIDGET.id()))
                .containsExactlyElementsOf(concat(earlier, later));
        assertThat(inventory.productInstances(WINE.id())).hasSize(3);
        assertThat(inventory.productTypes()).containsExactly(WIDGET, WINE);
        assertThat(inventory.productInstances(new ProductIdentifier("unknown"))).isEmpty();
        assertThat(inventory.numberAvailable(new ProductIdentifier("unknown"))).isZero();
    }

    @Test
    @DisplayName("§8.4 adding an instance of an unknown type creates its entry")
    void unknownTypeCreatesEntry() {
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isEmpty();
        inventory.addProductInstance(instance(WIDGET, "w-1"), T1);
        assertThat(inventory.findInventoryEntry(WIDGET.id())).contains(new InventoryEntry(WIDGET, null, null));
        assertThat(inventory.productTypes()).containsExactly(WIDGET);
    }

    @Test
    @DisplayName("§8.4 adding an entry again replaces its policies and keeps its stock")
    void entryReplaced() {
        stock(inventory, WINE, 1, 2, T1);
        InventoryEntry adultsOnly = new InventoryEntry(WINE, ADULTS, null);
        inventory.addInventoryEntry(adultsOnly);
        assertThat(inventory.findInventoryEntry(WINE.id())).contains(adultsOnly);
        assertThat(inventory.numberAvailable(WINE.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("§8.9 instances in stock need serial numbers")
    void serialNumbersNeeded() {
        assertThatThrownBy(() -> inventory.addProductInstance(new ProductInstance(null, WIDGET, null, null), T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("serial number");
        inventory.addProductInstance(instance(WIDGET, "w-1"), T1);
        assertThatThrownBy(() -> inventory.addProductInstance(instance(WINE, "w-1"), T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("w-1");
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(1);
        assertThat(inventory.findInventoryEntry(WINE.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.4 selling removes the instance")
    void sellingRemoves() {
        stock(inventory, WIDGET, 1, 20, T1);
        inventory.removeProductInstance(new SerialNumber("widget-7"));
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(19);
        assertThat(inventory.productInstances(WIDGET.id())).doesNotContain(instance(WIDGET, "widget-7"));
        assertThatThrownBy(() -> inventory.removeProductInstance(new SerialNumber("widget-7")))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("widget-7");
    }

    @Test
    @DisplayName("§8.4 an entry holding stock can't be removed")
    void entryWithStockKept() {
        stock(inventory, WIDGET, 1, 1, T1);
        assertThatThrownBy(() -> inventory.removeInventoryEntry(WIDGET.id()))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§8.4");
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isPresent();

        inventory.removeProductInstance(new SerialNumber("widget-1"));
        inventory.removeInventoryEntry(WIDGET.id());
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isEmpty();
        assertThat(inventory.productTypes()).isEmpty();
        assertThatThrownBy(() -> inventory.removeInventoryEntry(WIDGET.id()))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§8.4 an entry needs a product type")
    void nullsRefused() {
        assertThatThrownBy(() -> new InventoryEntry(null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("type");
        assertThatThrownBy(() -> inventory.addProductInstance(instance(WIDGET, "w-1"), null))
                .isInstanceOf(NullPointerException.class).hasMessage("at");
        assertThatThrownBy(() -> inventory.addInventoryEntry(null)).isInstanceOf(NullPointerException.class);
    }

    private static List<ProductInstance> concat(List<ProductInstance> first, List<ProductInstance> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).toList();
    }
}
