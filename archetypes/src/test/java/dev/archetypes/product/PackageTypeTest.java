package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PackageTypeTest {

    static ProductIdentifier id(String identifier) {
        return new ProductIdentifier(identifier);
    }

    static ProductType product(String identifier, String price) {
        return new ProductType(id(identifier), identifier, null, null, null, List.of(new Price(gbp(price))));
    }

    static ProductInstance item(String identifier, String price) {
        return new ProductInstance(null, product(identifier, price), null, null);
    }

    static ProductInstance item(String identifier) {
        return item(identifier, "1.00");
    }

    static List<ProductInstance> contents(String... identifiers) {
        return Arrays.stream(identifiers).map(PackageTypeTest::item).toList();
    }

    static ProductSet set(String name, String... identifiers) {
        return new ProductSet(name, Arrays.stream(identifiers).map(PackageTypeTest::id)
                .collect(java.util.stream.Collectors.toSet()));
    }

    static final ProductSet STARTERS = set("S", "crudites", "potage", "calamars", "chevre");
    static final ProductSet MAINS = set("M", "plat-du-jour", "poulet", "veau", "agneau");
    static final ProductSet DESSERTS = set("D", "fromages", "tarte", "creme-brulee", "chariot");

    static PackageType setMenu(PricingStrategy strategy) {
        return new PackageType(product("MENU", "25.00"), List.of(
                new IsSubsetOf("PS", STARTERS, 1, 1),
                new IsSubsetOf("PM", MAINS, 1, 1),
                new IsSubsetOf("PD", DESSERTS, 1, 1)), strategy);
    }

    static PackageType setMenu() {
        return setMenu(PricingStrategy.ASSIGNED);
    }

    @Test
    @DisplayName("§7.14 a package type wraps a product type with propositions of inclusion and a pricing strategy")
    void fields() {
        PackageType menu = setMenu();

        assertThat(menu.type()).isEqualTo(product("MENU", "25.00"));
        assertThat(menu.propositions()).extracting(PropositionOfInclusion::name).containsExactly("PS", "PM", "PD");
        assertThat(menu.pricingStrategy()).isEqualTo(PricingStrategy.ASSIGNED);
        assertThat(PricingStrategy.values()).containsExactly(PricingStrategy.ASSIGNED, PricingStrategy.AGGREGATED);
    }

    @Test
    @DisplayName("§7.17 a package type's product sets are those its propositions use, and its components their union")
    void setsAndComponents() {
        ProductSet zip = set("Zip", "zip");
        PackageType pc = new PackageType(product("PC", "999.00"), List.of(
                new IsSubsetOf("IncludeDrive", set("Device1", "dvd", "combo"), 1, 1),
                new ConditionalPropositionOfInclusion("IfCombo", new IsSubsetOf("C", set("Combo", "combo"), 1, 1),
                        List.of(new IsSubsetOf("IncludeZip1", zip, 0, 1))),
                new ConditionalPropositionOfInclusion("IfDvd", new IsSubsetOf("D", set("DVD", "dvd"), 1, 1),
                        List.of(new IsSubsetOf("IncludeZip2", zip, 0, 1)))), PricingStrategy.ASSIGNED);

        assertThat(pc.productSets()).extracting(ProductSet::name)
                .containsExactly("Device1", "Combo", "Zip", "DVD");
        assertThat(pc.productSet("Zip")).contains(zip);
        assertThat(pc.productSet("Monitor")).isEmpty();
        assertThat(pc.components()).containsExactlyInAnyOrder(id("dvd"), id("combo"), id("zip"));
    }

    @Test
    @DisplayName("§7.17 two different product sets can't share a name in one package type")
    void setNamesUnique() {
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), List.of(
                new IsSubsetOf("P1", set("S", "a"), 1, 1),
                new IsSubsetOf("P2", set("S", "b"), 1, 1)), PricingStrategy.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.17");
    }

    @Test
    @DisplayName("§7.18 two unconditional propositions can't share a product set: counting would not add them up, "
            + "so duplicates take IsSelectionOf")
    void oneUnconditionalPropositionPerSet() {
        ProductSet s = set("S", "a", "b");
        assertThatThrownBy(() -> new PackageType(product("PKG", "5.00"), List.of(
                new IsSubsetOf("P1", s, 1, 1), new IsSubsetOf("P2", s, 0, 1)), PricingStrategy.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18")
                .hasMessageContaining("IsSelectionOf");
        assertThatThrownBy(() -> new PackageType(product("PKG", "5.00"), List.of(
                new IsSubsetOf("P1", s, 1, 1), new IsSelectionOf("P2", s, 0, 3)), PricingStrategy.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        // A set may still appear in a conditional as well as at the top level.
        assertThat(new PackageType(product("PKG", "5.00"), List.of(new IsSubsetOf("P1", s, 0, 1),
                new ConditionalPropositionOfInclusion("C", new IsSubsetOf("Q", s, 1, 1),
                        List.of(new IsSubsetOf("R", set("T", "c"), 1, 1)))), PricingStrategy.ASSIGNED)
                .propositions()).hasSize(2);
    }

    @Test
    @DisplayName("§7.14 a package type can't be one of its own components")
    void notItsOwnComponent() {
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), List.of(
                new IsSubsetOf("P", set("S", "MENU", "a"), 1, 1)), PricingStrategy.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.14");
    }

    @Test
    @DisplayName("§7.17 a package type needs a type, at least one proposition and a pricing strategy")
    void requiredFields() {
        List<PropositionOfInclusion> one = List.of(new IsSubsetOf("P", STARTERS, 1, 1));
        assertThatThrownBy(() -> new PackageType(null, one, PricingStrategy.ASSIGNED))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("type");
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), null, PricingStrategy.ASSIGNED))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("propositions");
        List<PropositionOfInclusion> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), withNull, PricingStrategy.ASSIGNED))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("propositions");
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), one, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("pricingStrategy");
        assertThatThrownBy(() -> new PackageType(product("MENU", "25.00"), List.of(), PricingStrategy.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.17");

        List<PropositionOfInclusion> propositions = new ArrayList<>(one);
        PackageType menu = new PackageType(product("MENU", "25.00"), propositions, PricingStrategy.ASSIGNED);
        propositions.clear();
        assertThat(menu.propositions()).hasSize(1);
        assertThatThrownBy(() -> menu.productSet(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.14 package types are equal by their product type's identifier")
    void equality() {
        PackageType menu = setMenu();
        PackageType repriced = setMenu(PricingStrategy.AGGREGATED);

        assertThat(menu).isEqualTo(repriced).hasSameHashCodeAs(repriced);
        assertThat(menu).isNotEqualTo(new PackageType(product("MENU-2", "25.00"), menu.propositions(),
                PricingStrategy.ASSIGNED));
        assertThat(menu).isNotEqualTo(menu.type());
    }

    @Test
    @DisplayName("§7.14 the set menu takes exactly one starter, one main and one dessert")
    void setMenuValidation() {
        PackageType menu = setMenu();

        assertThat(menu.validatePackage(contents("potage", "veau", "tarte"))).isTrue();
        assertThat(menu.validatePackage(contents("tarte", "potage", "veau"))).isTrue();
        assertThat(menu.validatePackage(contents("potage", "veau"))).isFalse();
        assertThat(menu.validatePackage(contents("potage", "calamars", "veau", "tarte"))).isFalse();
        assertThat(menu.validatePackage(List.of())).isFalse();
        assertThat(menu.unmetPropositions(contents("potage", "veau")))
                .extracting(PropositionOfInclusion::name).containsExactly("PD");
        assertThat(menu.unmetPropositions(contents("potage", "veau", "tarte"))).isEmpty();
    }

    @Test
    @DisplayName("§7.17 a package may only hold products some proposition that applies admits")
    void onlyAdmitted() {
        PackageType menu = setMenu();

        assertThat(menu.validatePackage(contents("potage", "veau", "tarte", "coffee"))).isFalse();
        assertThat(menu.unadmitted(contents("potage", "coffee", "tea", "coffee")))
                .containsExactly(id("coffee"), id("tea"));
        assertThat(menu.unadmitted(contents("potage"))).isEmpty();
    }

    @Test
    @DisplayName("§7.18 the empty package is legal when the propositions allow it")
    void emptyPackage() {
        PackageType optional = new PackageType(product("EXTRAS", "5.00"),
                List.of(new IsSubsetOf("P", STARTERS, 0, 1)), PricingStrategy.ASSIGNED);

        assertThat(optional.validatePackage(List.of())).isTrue();
    }

    @Test
    @DisplayName("§7.14 validating needs contents, without nulls")
    void validationNeedsContents() {
        PackageType menu = setMenu();
        List<ProductInstance> withNull = new ArrayList<>();
        withNull.add(null);

        assertThatThrownBy(() -> menu.validatePackage(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
        assertThatThrownBy(() -> menu.validatePackage(withNull))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
        assertThatThrownBy(() -> menu.validatePackage(List.of(), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("relationships");
    }

    @Test
    @DisplayName("§7.20 given the product relationships, a package can't hold two products recorded as incompatible")
    void incompatibleContents() {
        ProductRelationships relationships = new ProductRelationships();
        relationships.add(new ProductRelationship(ProductRelationshipKind.INCOMPATIBLE_WITH, id("chariot"),
                Set.of(id("veau"))));
        relationships.add(new ProductRelationship(ProductRelationshipKind.COMPATIBLE_WITH, id("tarte"),
                Set.of(id("veau"))));
        PackageType menu = setMenu();

        assertThat(menu.validatePackage(contents("potage", "veau", "chariot"))).isTrue();
        assertThat(menu.validatePackage(contents("potage", "veau", "chariot"), relationships)).isFalse();
        assertThat(menu.validatePackage(contents("potage", "veau", "tarte"), relationships)).isTrue();
        assertThat(menu.validatePackage(contents("potage", "veau"), relationships)).isFalse();
        assertThat(menu.incompatibleContents(contents("potage", "veau", "chariot"), relationships))
                .containsExactly(Set.of(id("veau"), id("chariot")));
    }

    @Test
    @DisplayName("§7.20 two instances of one type are never incompatible with each other")
    void sameTypeNotIncompatibleWithItself() {
        ProductRelationships relationships = new ProductRelationships();
        PackageType doubles = new PackageType(product("TWO", "5.00"),
                List.of(new IsSelectionOf("P", set("S", "a"), 2, 2)), PricingStrategy.ASSIGNED);

        assertThat(doubles.validatePackage(contents("a", "a"), relationships)).isTrue();
    }

    @Test
    @DisplayName("§7.19 the book's PC package enforces its standard features, options and dependent choices")
    void pcExample() {
        PackageType pc = PcExample.pc();
        List<String> base = List.of("2ghz", "floppy", "chassis", "keyboard", "mouse", "hd40", "std17", "mx",
                "sblive", "stereo");

        assertThat(pc.validatePackage(config(base, "dvd", "winxp", "mem1024"))).isTrue();
        assertThat(pc.validatePackage(config(base, "dvd", "cdrw", "zip", "winme", "mem512"))).isTrue();
        assertThat(pc.validatePackage(config(base, "combo", "zip", "win2000", "mem256"))).isTrue();
        // Windows ME can't address more than 512 MB.
        assertThat(pc.unmetPropositions(config(base, "dvd", "winme", "mem768")))
                .extracting(PropositionOfInclusion::name).containsExactly("IfOSIsWinME");
        // A combo drive already writes CDs.
        assertThat(pc.validatePackage(config(base, "combo", "cdrw", "winxp", "mem256"))).isFalse();
        assertThat(pc.validatePackage(config(base, "dvd", "combo", "winxp", "mem256"))).isFalse();
        assertThat(pc.validatePackage(config(base, "dvd", "winxp", "winme", "mem256"))).isFalse();
        assertThat(pc.validatePackage(config(base.subList(1, base.size()), "dvd", "winxp", "mem256"))).isFalse();
        assertThat(pc.validatePackage(config(base, "dvd", "winxp"))).isFalse();
    }

    static List<ProductInstance> config(List<String> base, String... extra) {
        return contents(Stream.concat(base.stream(), Arrays.stream(extra)).toArray(String[]::new));
    }

    /** The PC package of §7.19, with short identifiers. */
    static final class PcExample {

        static PackageType pc() {
            ProductSet win = set("Win", "winme", "winxp", "winxppro", "win2000");
            ProductSet zip = set("Zip", "zip");
            return new PackageType(product("PC", "999.00"), List.of(
                    new IsSubsetOf("IncludeAllStandardFeatures",
                            set("StandardFeatures", "2ghz", "floppy", "chassis", "keyboard", "mouse"), 5, 5),
                    new IsSubsetOf("IncludeOneHardDrive", set("HardDrive", "hd40", "hd40t", "hd60t", "hd80"), 1, 1),
                    new IsSubsetOf("IncludeOneMonitor", set("Monitor", "std17", "pro17", "lcd15"), 1, 1),
                    new IsSubsetOf("IncludeOneVideoCard", set("VideoCard", "mx", "ti200", "ti500"), 1, 1),
                    new IsSubsetOf("IncludeDVDOrComboDrive", set("Device1", "dvd", "combo"), 1, 1),
                    new IsSubsetOf("IncludeSoundCard", set("SoundCard", "sblive"), 1, 1),
                    new IsSubsetOf("IncludeSpeakers", set("Speakers", "stereo"), 1, 1),
                    new IsSubsetOf("IncludeWindowsOS", win, 1, 1),
                    new ConditionalPropositionOfInclusion("IfOSIsWinME",
                            new IsSubsetOf("WinMEChosen", set("WinME", "winme"), 1, 1),
                            List.of(new IsSubsetOf("IncludeWinMEMemory",
                                    set("WinMEMemory", "mem256", "mem384", "mem512"), 1, 1))),
                    new ConditionalPropositionOfInclusion("IfOSIsNotWinME",
                            new IsSubsetOf("WinOtherChosen", set("WinOther", "winxp", "winxppro", "win2000"), 1, 1),
                            List.of(new IsSubsetOf("IncludeOtherMemory", set("WinOtherMemory", "mem256", "mem384",
                                    "mem512", "mem768", "mem1024", "mem2048"), 1, 1))),
                    new ConditionalPropositionOfInclusion("IfComboDrive",
                            new IsSubsetOf("ComboChosen", set("Combo", "combo"), 1, 1),
                            List.of(new IsSubsetOf("IncludeZip1", zip, 0, 1))),
                    new ConditionalPropositionOfInclusion("IfDVDDrive",
                            new IsSubsetOf("DVDChosen", set("DVD", "dvd"), 1, 1),
                            List.of(new IsSubsetOf("IncludeCDRW", set("CDRW", "cdrw"), 0, 1),
                                    new IsSubsetOf("IncludeZip2", zip, 0, 1)))),
                    PricingStrategy.ASSIGNED);
        }
    }
}
