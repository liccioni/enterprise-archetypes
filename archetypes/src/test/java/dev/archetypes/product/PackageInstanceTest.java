package dev.archetypes.product;

import static dev.archetypes.product.PackageTypeTest.contents;
import static dev.archetypes.product.PackageTypeTest.item;
import static dev.archetypes.product.PackageTypeTest.product;
import static dev.archetypes.product.PackageTypeTest.setMenu;
import static dev.archetypes.product.PriceTest.EUR;
import static dev.archetypes.product.PriceTest.NOW;
import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Money;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PackageInstanceTest {

    static final RuleContext ANYONE = RuleContext.named("sale");

    static ProductInstance menuSold() {
        return new ProductInstance(null, setMenu().type(), null, null);
    }

    @Test
    @DisplayName("§7.14 a package instance wraps the instance sold and holds its contents")
    void fields() {
        List<ProductInstance> contents = contents("potage", "veau", "tarte");
        PackageInstance dinner = new PackageInstance(setMenu(), menuSold(), contents);

        assertThat(dinner.type()).isEqualTo(setMenu());
        assertThat(dinner.instance()).isEqualTo(menuSold());
        assertThat(dinner.contents()).isEqualTo(contents);
    }

    @Test
    @DisplayName("§7.14 a package instance's instance is of the package's own type")
    void instanceOfPackageType() {
        ProductInstance other = new ProductInstance(null, product("MENU-2", "25.00"), null, null);

        assertThatThrownBy(() -> new PackageInstance(setMenu(), other, contents("potage", "veau", "tarte")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.14");
    }

    @Test
    @DisplayName("§7.18 a package instance's contents must make a valid package, else the broken rules are named")
    void validContents() {
        assertThatThrownBy(() -> new PackageInstance(setMenu(), menuSold(), contents("potage", "veau")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18")
                .hasMessageContaining("PD");
        assertThatThrownBy(() -> new PackageInstance(setMenu(), menuSold(),
                contents("potage", "veau", "tarte", "coffee")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18")
                .hasMessageContaining("coffee");
    }

    @Test
    @DisplayName("§7.14 a package instance needs a type, an instance and contents, and keeps its own copy of them")
    void requiredFields() {
        List<ProductInstance> contents = new ArrayList<>(contents("potage", "veau", "tarte"));
        assertThatThrownBy(() -> new PackageInstance(null, menuSold(), contents))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("type");
        assertThatThrownBy(() -> new PackageInstance(setMenu(), null, contents))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("instance");
        assertThatThrownBy(() -> new PackageInstance(setMenu(), menuSold(), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");

        PackageInstance dinner = new PackageInstance(setMenu(), menuSold(), contents);
        contents.clear();
        assertThat(dinner.contents()).hasSize(3);
    }

    @Test
    @DisplayName("§7.23 an ASSIGNED package costs the cheapest of its own prices that applies, whatever it holds")
    void assigned() {
        Price lunch = new Price(gbp("19.00"), ValidityPeriod.between(NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(1))), null);
        Price expired = new Price(gbp("9.00"), ValidityPeriod.between(NOW.minus(Duration.ofDays(9)),
                NOW.minus(Duration.ofDays(8))), null);
        ProductType menuType = new ProductType(new ProductIdentifier("MENU"), "Menu", null, null, null,
                List.of(new Price(gbp("25.00")), lunch, expired));
        PackageType menu = new PackageType(menuType, setMenu().propositions(), PricingStrategy.ASSIGNED);

        assertThat(menu.priceFor(contents("potage", "veau", "tarte"), ANYONE, NOW)).contains(gbp("19.00"));
        assertThat(menu.priceFor(List.of(), ANYONE, NOW)).contains(gbp("19.00"));
        assertThat(menu.priceFor(List.of(), ANYONE, NOW.plus(Duration.ofDays(5)))).contains(gbp("25.00"));

        ProductType onlyExpired = new ProductType(new ProductIdentifier("MENU"), "Menu", null, null, null,
                List.of(expired));
        assertThat(new PackageType(onlyExpired, setMenu().propositions(), PricingStrategy.ASSIGNED)
                .priceFor(List.of(), ANYONE, NOW)).isEmpty();
    }

    @Test
    @DisplayName("§7.23 an AGGREGATED package costs the sum of each content's cheapest price that applies")
    void aggregated() {
        PackageType menu = setMenu(PricingStrategy.AGGREGATED);

        assertThat(menu.priceFor(List.of(item("potage", "6.50"), item("veau", "18.00"), item("tarte", "5.50")),
                ANYONE, NOW)).contains(gbp("30.00"));
        assertThat(menu.priceFor(List.of(), ANYONE, NOW)).contains(gbp("0"));
    }

    @Test
    @DisplayName("§7.23 a component's preconditions pick the price it is offered at inside the package")
    void aggregatedWithPreconditions() {
        RuleSet inMenu = RuleSet.of("inMenu", Rule.builder("inMenu").proposition("boughtInMenu").build());
        ProductType veal = new ProductType(new ProductIdentifier("veau"), "Veal", null, null, null,
                List.of(new Price(gbp("18.00")), new Price(gbp("14.00"), ValidityPeriod.ALWAYS, inMenu)));
        List<ProductInstance> contents = List.of(item("potage", "6.50"),
                new ProductInstance(null, veal, null, null), item("tarte", "5.50"));
        PackageType menu = setMenu(PricingStrategy.AGGREGATED);

        assertThat(menu.priceFor(contents, ANYONE.withProposition("boughtInMenu", true), NOW))
                .contains(gbp("26.00"));
        assertThat(menu.priceFor(contents, ANYONE.withProposition("boughtInMenu", false), NOW))
                .contains(gbp("30.00"));
    }

    @Test
    @DisplayName("§7.23 an AGGREGATED package has no price when one of its contents has none that applies")
    void aggregatedMissingPrice() {
        Price expired = new Price(gbp("6.50"), ValidityPeriod.between(NOW.minus(Duration.ofDays(9)),
                NOW.minus(Duration.ofDays(8))), null);
        ProductType soup = new ProductType(new ProductIdentifier("potage"), "Soup", null, null, null,
                List.of(expired));
        List<ProductInstance> contents = List.of(new ProductInstance(null, soup, null, null),
                item("veau", "18.00"), item("tarte", "5.50"));

        assertThat(setMenu(PricingStrategy.AGGREGATED).priceFor(contents, ANYONE, NOW)).isEmpty();
    }

    @Test
    @DisplayName("§7.23 an AGGREGATED package's contents are priced in the package's currency")
    void aggregatedCurrency() {
        ProductType euroSoup = new ProductType(new ProductIdentifier("potage"), "Soup", null, null, null,
                List.of(new Price(new Money(new BigDecimal("7.00"), EUR))));
        List<ProductInstance> contents = List.of(new ProductInstance(null, euroSoup, null, null),
                item("veau", "18.00"), item("tarte", "5.50"));

        assertThatThrownBy(() -> setMenu(PricingStrategy.AGGREGATED).priceFor(contents, ANYONE, NOW))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.23");
    }

    @Test
    @DisplayName("§7.23 pricing needs contents, a context and a time")
    void pricingNeedsArguments() {
        PackageType menu = setMenu(PricingStrategy.ASSIGNED);
        assertThatThrownBy(() -> menu.priceFor(null, ANYONE, NOW))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
        assertThatThrownBy(() -> menu.priceFor(List.of(), null, NOW))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("context");
        assertThatThrownBy(() -> menu.priceFor(List.of(), ANYONE, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("at");
        List<ProductInstance> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> setMenu(PricingStrategy.AGGREGATED).priceFor(withNull, ANYONE, NOW))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
    }

    @Test
    @DisplayName("§7.23 an ASSIGNED package's contents mustn't hold nulls either")
    void assignedNullContents() {
        List<ProductInstance> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> setMenu(PricingStrategy.ASSIGNED).priceFor(withNull, ANYONE, NOW))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
    }

    @Test
    @DisplayName("§7.23 an AGGREGATED package can't be sold at one of its type's own prices, only its contents' sum")
    void aggregatedNotSoldAtTypePrice() {
        PackageType menu = setMenu(PricingStrategy.AGGREGATED);
        ProductInstance atFromPrice = new ProductInstance(null, menu.type(), null, menu.type().prices().getFirst());

        assertThatThrownBy(() -> new PackageInstance(menu, atFromPrice, contents("potage", "veau", "tarte")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.23");
        assertThat(new PackageInstance(setMenu(PricingStrategy.ASSIGNED),
                new ProductInstance(null, menu.type(), null, menu.type().prices().getFirst()),
                contents("potage", "veau", "tarte")).instance().salePrice()).isNotNull();
    }

    @Test
    @DisplayName("§7.14 one serial-numbered product can't be in a package twice")
    void serialNumberedOnce() {
        ProductInstance numbered = new ProductInstance(new SerialNumber("SN-1"), product("a", "1.00"), null, null);
        PackageType doubles = new PackageType(product("TWO", "5.00"),
                List.of(new IsSelectionOf("P", PackageTypeTest.set("S", "a"), 2, 2)), PricingStrategy.ASSIGNED);
        ProductInstance sold = new ProductInstance(null, doubles.type(), null, null);

        assertThatThrownBy(() -> new PackageInstance(doubles, sold, List.of(numbered, numbered)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.14")
                .hasMessageContaining("SN-1");
        ProductInstance other = new ProductInstance(new SerialNumber("SN-2"), product("a", "1.00"), null, null);
        assertThat(new PackageInstance(doubles, sold, List.of(numbered, other)).contents()).hasSize(2);
        assertThat(new PackageInstance(doubles, sold, contents("a", "a")).contents()).hasSize(2);
    }

    @Test
    @DisplayName("§7.23 a package instance is priced by its type from its own contents")
    void instancePrice() {
        List<ProductInstance> contents = List.of(item("potage", "6.50"), item("veau", "18.00"),
                item("tarte", "5.50"));
        ProductInstance sold = new ProductInstance(null, setMenu().type(), null, null);

        assertThat(new PackageInstance(setMenu(PricingStrategy.AGGREGATED), sold, contents).price(ANYONE, NOW))
                .contains(gbp("30.00"));
        assertThat(new PackageInstance(setMenu(PricingStrategy.ASSIGNED), sold, contents).price(ANYONE, NOW))
                .contains(gbp("25.00"));
    }

    @Test
    @DisplayName("§7.23 an aggregated price is sold as an arbitrary price, since the type doesn't offer it")
    void aggregatedSoldAsArbitraryPrice() {
        List<ProductInstance> contents = List.of(item("potage", "6.50"), item("veau", "18.00"),
                item("tarte", "5.50"));
        PackageType menu = setMenu(PricingStrategy.AGGREGATED);
        Money total = menu.priceFor(contents, ANYONE, NOW).orElseThrow();

        ProductInstance sold = new ProductInstance(null, menu.type(), null,
                new ArbitraryPrice(total, "aggregated package price", null));
        assertThat(new PackageInstance(menu, sold, contents).instance().salePrice().amount()).isEqualTo(total);
        assertThat(Set.of(menu.type().prices().getFirst().amount())).doesNotContain(total);
    }
}
