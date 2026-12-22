package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The proposition {@code isSubsetOf(T, S, min, max)}: a package holds between {@code minimum} and {@code maximum}
 * contents of types in {@code productSet}, no two of the same type (§7.18).
 *
 * @param name what the package specification calls it
 * @param productSet S
 * @param minimum at least zero
 * @param maximum at least {@code minimum}, at most the set's size
 */
public record IsSubsetOf(String name, ProductSet productSet, int minimum, int maximum)
        implements PropositionOfInclusion {

    public IsSubsetOf {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(productSet, "productSet");
        if (minimum < 0 || minimum > maximum || maximum > productSet.size()) {
            throw new IllegalArgumentException("§7.18 proposition " + name + " needs 0 <= min <= max <= |"
                    + productSet.name() + "| (" + productSet.size() + "), not " + minimum + ".." + maximum);
        }
    }

    @Override
    public boolean isSatisfiedBy(List<ProductIdentifier> contents) {
        Objects.requireNonNull(contents, "contents");
        List<ProductIdentifier> chosen = contents.stream().filter(productSet::contains).toList();
        Set<ProductIdentifier> distinct = new HashSet<>(chosen);
        return distinct.size() == chosen.size() && chosen.size() >= minimum && chosen.size() <= maximum;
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
