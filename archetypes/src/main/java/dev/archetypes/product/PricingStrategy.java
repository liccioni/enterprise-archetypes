package dev.archetypes.product;

/** How a package type's price is worked out (§7.23, Table 7.10). */
public enum PricingStrategy {
    /** The business sets the package's own prices, whatever it contains, e.g. a set menu. */
    ASSIGNED,
    /** The package costs the sum of its contents' prices. */
    AGGREGATED
}
