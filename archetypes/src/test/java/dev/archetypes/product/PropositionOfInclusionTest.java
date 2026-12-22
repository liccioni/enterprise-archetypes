package dev.archetypes.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PropositionOfInclusionTest {

    static final ProductIdentifier P1 = new ProductIdentifier("p1");
    static final ProductIdentifier P2 = new ProductIdentifier("p2");
    static final ProductIdentifier P3 = new ProductIdentifier("p3");
    static final ProductIdentifier P4 = new ProductIdentifier("p4");
    static final ProductIdentifier P5 = new ProductIdentifier("p5");

    static ProductSet set(String name, ProductIdentifier... ids) {
        return new ProductSet(name, Set.of(ids));
    }

    static List<ProductIdentifier> t(ProductIdentifier... ids) {
        return List.of(ids);
    }

    @Test
    @DisplayName("§7.17 a product set is a named set of product identifiers, at least one")
    void productSet() {
        ProductSet s = set("S", P1, P2);

        assertThat(s.name()).isEqualTo("S");
        assertThat(s.productReferences()).containsExactlyInAnyOrder(P1, P2);
        assertThat(s.contains(P1)).isTrue();
        assertThat(s.contains(P3)).isFalse();
        assertThat(s.size()).isEqualTo(2);

        assertThatThrownBy(() -> new ProductSet(" ", Set.of(P1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProductSet("S", null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("productReferences");
        assertThatThrownBy(() -> new ProductSet("S", Set.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.17");
        Set<ProductIdentifier> withNull = new HashSet<>();
        withNull.add(null);
        assertThatThrownBy(() -> new ProductSet("S", withNull)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> set("S", P1).contains(null)).isInstanceOf(NullPointerException.class);

        Set<ProductIdentifier> ids = new HashSet<>(Set.of(P1));
        ProductSet copy = new ProductSet("S", ids);
        ids.add(P2);
        assertThat(copy.productReferences()).containsExactly(P1);
    }

    @Test
    @DisplayName("§7.18 isSubsetOf holds when between min and max contents are of types in the set")
    void subsetCounts() {
        IsSubsetOf p = new IsSubsetOf("P", set("S", P1, P2, P3, P4), 2, 4);

        assertThat(p.name()).isEqualTo("P");
        assertThat(p.isSatisfiedBy(t(P1))).isFalse();
        assertThat(p.isSatisfiedBy(t(P1, P2))).isTrue();
        assertThat(p.isSatisfiedBy(t(P1, P2, P3, P4, P5))).isTrue();
        assertThat(p.isSatisfiedBy(t(P5))).isFalse();
    }

    @Test
    @DisplayName("§7.18 isSubsetOf takes a subset: no two contents from the set may share a type")
    void subsetHasNoDuplicates() {
        IsSubsetOf p = new IsSubsetOf("P", set("S", P1, P2, P3, P4), 2, 4);

        assertThat(p.isSatisfiedBy(t(P1, P1))).isFalse();
        assertThat(p.isSatisfiedBy(t(P1, P2, P2))).isFalse();
    }

    @Test
    @DisplayName("§7.18 isSelectionOf counts the same way but allows duplicates, and may exceed the set's size")
    void selection() {
        IsSelectionOf p = new IsSelectionOf("P", set("S", P1, P2), 2, 4);

        assertThat(p.name()).isEqualTo("P");
        assertThat(p.isSatisfiedBy(t(P1, P1))).isTrue();
        assertThat(p.isSatisfiedBy(t(P1, P2, P2, P1))).isTrue();
        assertThat(p.isSatisfiedBy(t(P1))).isFalse();
        assertThat(p.isSatisfiedBy(t(P1, P1, P1, P1, P1))).isFalse();
    }

    @Test
    @DisplayName("§7.18 a proposition needs min <= max, and isSubsetOf max <= |S|; none may be negative")
    void bounds() {
        ProductSet s = set("S", P1, P2);
        assertThatThrownBy(() -> new IsSubsetOf("P", s, -1, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        assertThatThrownBy(() -> new IsSubsetOf("P", s, 2, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        assertThatThrownBy(() -> new IsSubsetOf("P", s, 0, 3))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        assertThat(new IsSubsetOf("P", s, 0, 0).isSatisfiedBy(t())).isTrue();
        assertThatThrownBy(() -> new IsSelectionOf("P", s, -1, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        assertThatThrownBy(() -> new IsSelectionOf("P", s, 3, 2))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.18");
        assertThat(new IsSelectionOf("P", s, 5, 5).maximum()).isEqualTo(5);
    }

    @Test
    @DisplayName("§7.18 a proposition needs a name and a product set, and contents to test")
    void requiredFields() {
        ProductSet s = set("S", P1);
        assertThatThrownBy(() -> new IsSubsetOf(" ", s, 0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IsSubsetOf("P", null, 0, 1))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("productSet");
        assertThatThrownBy(() -> new IsSelectionOf(null, s, 0, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IsSelectionOf("P", null, 0, 1))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("productSet");
        assertThatThrownBy(() -> new IsSubsetOf("P", s, 0, 1).isSatisfiedBy(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
        assertThatThrownBy(() -> new IsSelectionOf("P", s, 0, 1).isSatisfiedBy(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
    }

    @Test
    @DisplayName("§7.18 a conditional proposition holds vacuously when its condition is false; else its whole body must")
    void conditional() {
        ProductSet s1 = set("S1", P1);
        ProductSet s2 = set("S2", P2);
        ConditionalPropositionOfInclusion p = new ConditionalPropositionOfInclusion("P3",
                new IsSubsetOf("C", s1, 1, 1), List.of(new IsSubsetOf("P4", s2, 1, 1)));

        assertThat(p.name()).isEqualTo("P3");
        assertThat(p.isSatisfiedBy(t())).isTrue();
        assertThat(p.isSatisfiedBy(t(P2))).isTrue();
        assertThat(p.isSatisfiedBy(t(P1, P2))).isTrue();
        assertThat(p.isSatisfiedBy(t(P1))).isFalse();
    }

    @Test
    @DisplayName("§7.18 a conditional proposition needs a name, a condition and at least one body proposition")
    void conditionalRequiredFields() {
        IsSubsetOf c = new IsSubsetOf("C", set("S1", P1), 1, 1);
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion(" ", c, List.of(c)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion("P", null, List.of(c)))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("condition");
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion("P", c, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("body");
        List<PropositionOfInclusion> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion("P", c, withNull))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("body");
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion("P", c, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.17");
        assertThatThrownBy(() -> new ConditionalPropositionOfInclusion("P", c, List.of(c)).isSatisfiedBy(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("contents");
    }

    @Test
    @DisplayName("§7.18 each proposition reports the product sets it uses, a conditional's from its condition and body")
    void productSets() {
        ProductSet s1 = set("S1", P1);
        ProductSet s2 = set("S2", P2);
        ProductSet s3 = set("S3", P3);
        PropositionOfInclusion nested = new ConditionalPropositionOfInclusion("P", new IsSubsetOf("C", s1, 1, 1),
                List.of(new IsSelectionOf("B1", s2, 0, 2), new ConditionalPropositionOfInclusion("Q",
                        new IsSubsetOf("C2", s2, 1, 1), List.of(new IsSubsetOf("B2", s3, 0, 0)))));

        assertThat(new IsSubsetOf("P", s1, 0, 1).productSets()).containsExactly(s1);
        assertThat(new IsSelectionOf("P", s2, 0, 1).productSets()).containsExactly(s2);
        assertThat(nested.productSets()).containsExactly(s1, s2, s2, s3);
    }

    @Test
    @DisplayName("§7.17 a proposition admits its set's types unless its maximum is zero; a conditional admits its "
            + "body's only while its condition holds, and never its condition's")
    void admits() {
        ProductSet s1 = set("S1", P1);
        ProductSet s2 = set("S2", P2);
        ProductSet s3 = set("S3", P3);
        ConditionalPropositionOfInclusion p = new ConditionalPropositionOfInclusion("P", new IsSubsetOf("C", s1, 1, 1),
                List.of(new IsSelectionOf("B1", s2, 0, 2), new IsSubsetOf("B2", s3, 0, 0)));

        assertThat(new IsSubsetOf("P", s1, 0, 1).admitted(t())).containsExactly(P1);
        assertThat(new IsSubsetOf("P", s1, 0, 0).admitted(t())).isEmpty();
        assertThat(new IsSelectionOf("P", s1, 0, 3).admitted(t())).containsExactly(P1);
        assertThat(new IsSelectionOf("P", s1, 0, 0).admitted(t())).isEmpty();
        assertThat(p.admitted(t(P1))).containsExactly(P2);
        assertThat(p.admitted(t())).isEmpty();
        assertThatThrownBy(() -> p.admitted(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IsSubsetOf("P", s1, 0, 1).admitted(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IsSelectionOf("P", s1, 0, 1).admitted(null))
                .isInstanceOf(NullPointerException.class);
    }

    /** Every multiset of at most {@code size} items from {@code from}, each listed in {@code from}'s order. */
    static List<List<ProductIdentifier>> configurations(List<ProductIdentifier> from, int size) {
        List<List<ProductIdentifier>> out = new ArrayList<>();
        extend(List.of(), 0, from, size, out);
        return out;
    }

    private static void extend(List<ProductIdentifier> config, int start, List<ProductIdentifier> from, int size,
            List<List<ProductIdentifier>> out) {
        out.add(config);
        if (config.size() == size) {
            return;
        }
        for (int i = start; i < from.size(); i++) {
            extend(Stream.concat(config.stream(), Stream.of(from.get(i))).toList(), i, from, size, out);
        }
    }

    /** The configurations a package type with {@code spec} accepts, admission included. */
    static List<List<ProductIdentifier>> validPackages(List<PropositionOfInclusion> spec,
            List<List<ProductIdentifier>> configurations) {
        PackageType type = new PackageType(PackageTypeTest.product("PKG", "1.00"), spec, PricingStrategy.ASSIGNED);
        return configurations.stream().filter(c -> type.validatePackage(
                c.stream().map(id -> PackageTypeTest.item(id.identifier())).toList())).toList();
    }

    static boolean allHold(List<PropositionOfInclusion> propositions, List<ProductIdentifier> contents) {
        return propositions.stream().allMatch(p -> p.isSatisfiedBy(contents));
    }

    @Test
    @DisplayName("§7.18 the book's first conditional example allows exactly [p1, p2], [p2] and []")
    void firstWorkedExample() {
        ProductSet s1 = set("S1", P1);
        ProductSet s2 = set("S2", P2);
        List<PropositionOfInclusion> spec = List.of(
                new IsSubsetOf("P1", s1, 0, 1),
                new IsSubsetOf("P2", s2, 0, 1),
                new ConditionalPropositionOfInclusion("P3", new IsSubsetOf("C", s1, 1, 1),
                        List.of(new IsSubsetOf("P4", s2, 1, 1))));

        List<List<ProductIdentifier>> legal = configurations(List.of(P1, P2), 3).stream()
                .filter(c -> allHold(spec, c)).toList();

        assertThat(legal).containsExactlyInAnyOrder(t(P1, P2), t(P2), t());
        assertThat(validPackages(spec, configurations(List.of(P1, P2), 3))).isEqualTo(legal);
    }

    @Test
    @DisplayName("§7.18 the book's second conditional example allows exactly the ten configurations it lists")
    void secondWorkedExample() {
        ProductSet s1 = set("S1", P1, P2);
        ProductSet s2 = set("S2", P3, P4);
        ProductSet s3 = set("S3", P5);
        List<PropositionOfInclusion> spec = List.of(
                new IsSubsetOf("P1", s1, 0, 1),
                new IsSubsetOf("P2", s2, 0, 1),
                new IsSubsetOf("P3", s3, 0, 1),
                new ConditionalPropositionOfInclusion("P4", new IsSubsetOf("C", s1, 1, 1),
                        List.of(new IsSubsetOf("P5", s2, 1, 1), new IsSubsetOf("P6", s3, 0, 0))));

        List<List<ProductIdentifier>> legal = configurations(List.of(P1, P2, P3, P4, P5), 4).stream()
                .filter(c -> allHold(spec, c)).toList();

        assertThat(legal).containsExactlyInAnyOrder(t(P1, P3), t(P1, P4), t(P2, P3), t(P2, P4), t(P3), t(P3, P5),
                t(P4), t(P4, P5), t(P5), t());
        assertThat(validPackages(spec, configurations(List.of(P1, P2, P3, P4, P5), 4))).isEqualTo(legal);
    }
}
