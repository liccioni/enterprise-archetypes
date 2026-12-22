package dev.archetypes.product;

import dev.archetypes.money.Money;
import dev.archetypes.rule.RuleContext;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Products sold together as one package, such as one diner's set menu (§7.14, Figure 7.13).
 *
 * <p>In the book this is a subclass of ProductInstance; here it wraps one, which carries the serial number and sale
 * price of the package as a whole. Incompatibilities between products (§7.20) aren't checked here: ask
 * {@link PackageType#validatePackage(List, ProductRelationships)} before building one.
 *
 * @param type the package type
 * @param instance the package as one product; of the package type's own product type. Under AGGREGATED it may not
 *     be sold at one of the type's own prices, only at an {@link ArbitraryPrice} (the contents' sum, §7.23)
 * @param contents the products in it; a valid package of {@code type} (§7.18). Several of one type are allowed, but
 *     not one serial-numbered product twice
 */
public record PackageInstance(PackageType type, ProductInstance instance, List<ProductInstance> contents) {

    public PackageInstance {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(contents, "contents");
        contents = List.copyOf(contents);
        if (!instance.type().id().equals(type.type().id())) {
            throw new IllegalArgumentException("§7.14 instance of " + instance.type().id().identifier()
                    + " can't be a package of " + type.type().id().identifier());
        }
        if (type.pricingStrategy() == PricingStrategy.AGGREGATED && instance.salePrice() instanceof Price) {
            throw new IllegalArgumentException("§7.23 package type " + type.type().id().identifier()
                    + " is AGGREGATED, so it sells at its contents' sum as an ArbitraryPrice, not at its own price");
        }
        Set<SerialNumber> serials = new HashSet<>();
        for (ProductInstance content : contents) {
            if (content.serialNumber() != null && !serials.add(content.serialNumber())) {
                throw new IllegalArgumentException("§7.14 product " + content.serialNumber().identifier()
                        + " is in the package more than once");
            }
        }
        if (!type.validatePackage(contents)) {
            throw new IllegalArgumentException("§7.18 contents aren't a valid package of "
                    + type.type().id().identifier() + "; not admitted: "
                    + type.unadmitted(contents).stream().map(ProductIdentifier::identifier)
                            .collect(Collectors.joining(", "))
                    + "; unmet: " + type.unmetPropositions(contents).stream().map(PropositionOfInclusion::name)
                            .collect(Collectors.joining(", ")));
        }
    }

    /** What this package costs at {@code at} in the situation {@code context}, by its type's pricing strategy. */
    public Optional<Money> price(RuleContext context, Instant at) {
        return type.priceFor(contents, context, at);
    }
}
