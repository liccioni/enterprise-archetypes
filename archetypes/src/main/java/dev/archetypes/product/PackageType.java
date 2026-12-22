package dev.archetypes.product;

import dev.archetypes.money.Money;
import dev.archetypes.rule.RuleContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A kind of product sold as a set of other products, and the rules for which combinations of them a package may
 * hold (§7.14–7.18, Figures 7.13 and 7.18), e.g. a set menu of one starter, one main and one dessert.
 *
 * <p>In the book this is a subclass of ProductType; here it wraps one, since product types are records. Its product
 * sets are those its propositions use, and its components the product types in them. A package is valid when every
 * content is admitted by a proposition that applies and every proposition holds (see {@link PropositionOfInclusion}).
 * Equal by its type's identifier. Two unconditional propositions can't use one product set: the book's idiom of
 * several {@code isSubsetOf} on one set to allow duplicates would mean something else here, since each counts the
 * whole package; {@link IsSelectionOf} allows duplicates instead.
 *
 * @param type the product type the package is sold as
 * @param propositions what a package must satisfy; at least one
 * @param pricingStrategy how its price is worked out (§7.23)
 */
public record PackageType(ProductType type, List<PropositionOfInclusion> propositions,
        PricingStrategy pricingStrategy) {

    public PackageType {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(propositions, "propositions");
        propositions.forEach(proposition -> Objects.requireNonNull(proposition, "propositions"));
        propositions = List.copyOf(propositions);
        Objects.requireNonNull(pricingStrategy, "pricingStrategy");
        if (propositions.isEmpty()) {
            throw new IllegalArgumentException(
                    "§7.17 package type " + type.id().identifier() + " needs at least one proposition of inclusion");
        }
        Map<String, ProductSet> sets = new LinkedHashMap<>();
        for (PropositionOfInclusion proposition : propositions) {
            for (ProductSet set : proposition.productSets()) {
                ProductSet kept = sets.putIfAbsent(set.name(), set);
                if (kept != null && !kept.equals(set)) {
                    throw new IllegalArgumentException("§7.17 package type " + type.id().identifier()
                            + " has two different product sets named " + set.name());
                }
                if (set.contains(type.id())) {
                    throw new IllegalArgumentException("§7.14 package type " + type.id().identifier()
                            + " can't be one of its own components");
                }
            }
        }
        Set<String> unconditional = new HashSet<>();
        for (PropositionOfInclusion proposition : propositions) {
            if (!(proposition instanceof ConditionalPropositionOfInclusion)
                    && !unconditional.add(proposition.productSets().getFirst().name())) {
                throw new IllegalArgumentException("§7.18 package type " + type.id().identifier()
                        + " has two unconditional propositions on product set "
                        + proposition.productSets().getFirst().name()
                        + "; each counts the whole package, so use one IsSelectionOf to allow duplicates");
            }
        }
    }

    /** The product sets the propositions use, each once, in the order first used. */
    public List<ProductSet> productSets() {
        Map<String, ProductSet> sets = new LinkedHashMap<>();
        propositions.forEach(p -> p.productSets().forEach(set -> sets.putIfAbsent(set.name(), set)));
        return List.copyOf(sets.values());
    }

    /** The product set called {@code name}. */
    public Optional<ProductSet> productSet(String name) {
        Objects.requireNonNull(name, "name");
        return productSets().stream().filter(set -> set.name().equals(name)).findFirst();
    }

    /** Every product type a package of this type could hold: those in its product sets. */
    public Set<ProductIdentifier> components() {
        Set<ProductIdentifier> components = new HashSet<>();
        productSets().forEach(set -> components.addAll(set.productReferences()));
        return Set.copyOf(components);
    }

    /** Whether {@code contents} make a valid package of this type (§7.14, §7.18). */
    public boolean validatePackage(List<ProductInstance> contents) {
        return unadmitted(contents).isEmpty() && unmetPropositions(contents).isEmpty();
    }

    /**
     * Whether {@code contents} make a valid package of this type and no two of their types are recorded in
     * {@code relationships} as incompatible (§7.15, §7.20).
     */
    public boolean validatePackage(List<ProductInstance> contents, ProductRelationships relationships) {
        Objects.requireNonNull(relationships, "relationships");
        return validatePackage(contents) && incompatibleContents(contents, relationships).isEmpty();
    }

    /** The propositions {@code contents} don't satisfy, in order. */
    public List<PropositionOfInclusion> unmetPropositions(List<ProductInstance> contents) {
        List<ProductIdentifier> ids = typesOf(contents);
        return propositions.stream().filter(p -> !p.isSatisfiedBy(ids)).toList();
    }

    /** The types among {@code contents} that no proposition applying to them admits, in order of first appearance. */
    public Set<ProductIdentifier> unadmitted(List<ProductInstance> contents) {
        List<ProductIdentifier> ids = typesOf(contents);
        Set<ProductIdentifier> admitted = new HashSet<>();
        propositions.forEach(p -> admitted.addAll(p.admitted(ids)));
        Set<ProductIdentifier> unadmitted = new LinkedHashSet<>(ids);
        unadmitted.removeAll(admitted);
        return Collections.unmodifiableSet(unadmitted);
    }

    /** Each pair of distinct types among {@code contents} that {@code relationships} records as incompatible. */
    public List<Set<ProductIdentifier>> incompatibleContents(List<ProductInstance> contents,
            ProductRelationships relationships) {
        Objects.requireNonNull(relationships, "relationships");
        List<ProductIdentifier> ids = List.copyOf(new LinkedHashSet<>(typesOf(contents)));
        List<Set<ProductIdentifier>> pairs = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                if (relationships.areIncompatible(ids.get(i), ids.get(j))) {
                    pairs.add(Set.of(ids.get(i), ids.get(j)));
                }
            }
        }
        return List.copyOf(pairs);
    }

    /**
     * What a package of this type holding {@code contents} costs at {@code at} in the situation {@code context}
     * (§7.23, Table 7.10). ASSIGNED: the cheapest of this type's own prices that applies, whatever the contents.
     * AGGREGATED: the sum of each content's cheapest price that applies (the cheapest, as for any product type, when
     * several apply); the context should carry whatever the
     * components' preconditions test, such as being bought in this package. This type's own prices are then
     * ignored, and since the sum isn't one of them a host sells at it with an {@link ArbitraryPrice}.
     *
     * @return empty if no price applies, or under AGGREGATED if some content has none
     * @throws IllegalArgumentException (§7.23) under AGGREGATED, if a content is priced in another currency
     * @throws java.util.NoSuchElementException if a price's preconditions need a fact the context lacks
     */
    public Optional<Money> priceFor(List<ProductInstance> contents, RuleContext context, Instant at) {
        Objects.requireNonNull(contents, "contents");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(at, "at");
        contents.forEach(content -> Objects.requireNonNull(content, "contents"));
        if (pricingStrategy == PricingStrategy.ASSIGNED) {
            return cheapest(type, context, at);
        }
        Money total = new Money(BigDecimal.ZERO, type.currency());
        for (ProductInstance content : contents) {
            if (!content.type().currency().equals(type.currency())) {
                throw new IllegalArgumentException("§7.23 package type " + type.id().identifier() + " is priced in "
                        + type.currency().alphabeticCode() + ", but " + content.type().id().identifier() + " in "
                        + content.type().currency().alphabeticCode());
            }
            Optional<Money> price = cheapest(content.type(), context, at);
            if (price.isEmpty()) {
                return Optional.empty();
            }
            total = total.add(price.get());
        }
        return Optional.of(total);
    }

    private static Optional<Money> cheapest(ProductType productType, RuleContext context, Instant at) {
        return productType.pricesFor(context, at).stream().findFirst().map(Price::amount);
    }

    private static List<ProductIdentifier> typesOf(List<ProductInstance> contents) {
        Objects.requireNonNull(contents, "contents");
        contents.forEach(content -> Objects.requireNonNull(content, "contents"));
        return contents.stream().map(content -> content.type().id()).toList();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PackageType that && type.equals(that.type);
    }

    @Override
    public int hashCode() {
        return type.hashCode();
    }
}
