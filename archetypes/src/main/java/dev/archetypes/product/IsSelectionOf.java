package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The proposition of multiple inclusion {@code isSelectionOf(T, S, min, max)}: a package holds between
 * {@code minimum} and {@code maximum} contents of types in {@code productSet}, duplicates allowed (§7.18).
 *
 * @param name what the package specification calls it
 * @param productSet S
 * @param minimum at least zero
 * @param maximum at least {@code minimum}; may exceed the set's size
 */
public record IsSelectionOf(String name, ProductSet productSet, int minimum, int maximum)
        implements PropositionOfInclusion {

    public IsSelectionOf {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(productSet, "productSet");
        if (minimum < 0 || minimum > maximum) {
            throw new IllegalArgumentException(
                    "§7.18 proposition " + name + " needs 0 <= min <= max, not " + minimum + ".." + maximum);
        }
    }

    @Override
    public boolean isSatisfiedBy(List<ProductIdentifier> contents) {
        Objects.requireNonNull(contents, "contents");
        long chosen = contents.stream().filter(productSet::contains).count();
        return chosen >= minimum && chosen <= maximum;
    }

    @Override
    public Set<ProductIdentifier> admitted(List<ProductIdentifier> contents) {
        Objects.requireNonNull(contents, "contents");
        return maximum == 0 ? Set.of() : productSet.productReferences();
    }

    @Override
    public List<ProductSet> productSets() {
        return List.of(productSet);
    }
}
