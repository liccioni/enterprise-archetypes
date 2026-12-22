package dev.archetypes.product;

import dev.archetypes.common.Preconditions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * {@code if condition then body}: when the condition holds for a package's contents, every body proposition must
 * too; when it doesn't, this holds (§7.18, Figure 7.18). E.g. if the PC has a combo drive, it may add a Zip drive.
 *
 * <p>Admission is not grounded: a body that admits the condition's own types lets a package hold them only
 * because it already does, e.g. {@code if isSubsetOf(T, S, 1, 1) then isSubsetOf(T, S, 1, 1)} admits a lone S. Admit
 * a condition's types from an unconditional proposition, as the book's examples do.
 *
 * @param name what the package specification calls it
 * @param condition when the body applies
 * @param body what must then hold; at least one
 */
public record ConditionalPropositionOfInclusion(String name, PropositionOfInclusion condition,
        List<PropositionOfInclusion> body) implements PropositionOfInclusion {

    public ConditionalPropositionOfInclusion {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(body, "body");
        body.forEach(proposition -> Objects.requireNonNull(proposition, "body"));
        body = List.copyOf(body);
        if (body.isEmpty()) {
            throw new IllegalArgumentException("§7.17 conditional proposition " + name + " needs a body");
        }
    }

    @Override
    public boolean isSatisfiedBy(List<ProductIdentifier> contents) {
        Objects.requireNonNull(contents, "contents");
        return !condition.isSatisfiedBy(contents) || body.stream().allMatch(p -> p.isSatisfiedBy(contents));
    }

    @Override
    public Set<ProductIdentifier> admitted(List<ProductIdentifier> contents) {
        if (!condition.isSatisfiedBy(contents)) {
            return Set.of();
        }
        Set<ProductIdentifier> admitted = new HashSet<>();
        body.forEach(proposition -> admitted.addAll(proposition.admitted(contents)));
        return Set.copyOf(admitted);
    }

    @Override
    public List<ProductSet> productSets() {
        List<ProductSet> sets = new ArrayList<>(condition.productSets());
        body.forEach(proposition -> sets.addAll(proposition.productSets()));
        return List.copyOf(sets);
    }
}
