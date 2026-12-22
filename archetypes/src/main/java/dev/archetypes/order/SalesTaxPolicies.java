package dev.archetypes.order;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * The prevailing sales tax policies, one per category (§9.9).
 *
 * <p>The book has the OrderManager keep them; they are separate here so that {@link OrderManager} stays a store of
 * orders. A {@link TaxOnLine} taken from a policy is a snapshot: change a rate by removing the policy and adding a
 * new one, and lines already written keep the old rate. Categories are bare names, as in the book, so one
 * registry holds one tax scheme (e.g. UK VAT); keep a registry per scheme or jurisdiction. Not thread-safe.
 */
public final class SalesTaxPolicies {

    private final Map<String, SalesTaxPolicy> policies = new LinkedHashMap<>();

    /** @throws IllegalArgumentException (§9.9) if a policy for that category is already kept */
    public void addSalesTaxPolicy(SalesTaxPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        if (policies.putIfAbsent(policy.taxationType(), policy) != null) {
            throw new IllegalArgumentException("§9.9 there is already a policy for " + policy.taxationType());
        }
    }

    /** @return false if there was no policy for that category */
    public boolean removeSalesTaxPolicy(String taxationType) {
        return policies.remove(Objects.requireNonNull(taxationType, "taxationType")) != null;
    }

    public Optional<SalesTaxPolicy> findSalesTaxPolicy(String taxationType) {
        return Optional.ofNullable(policies.get(Objects.requireNonNull(taxationType, "taxationType")));
    }

    /** The policies in the order they were added. */
    public List<SalesTaxPolicy> salesTaxPolicies() {
        return List.copyOf(policies.values());
    }

    /**
     * A tax for an order line or charge line at the prevailing rate for {@code taxationType}.
     *
     * @param comment nullable
     * @throws NoSuchElementException if there is no policy for that category
     */
    public TaxOnLine taxOnLine(String taxationType, String comment) {
        SalesTaxPolicy policy = findSalesTaxPolicy(taxationType)
                .orElseThrow(() -> new NoSuchElementException("no sales tax policy for " + taxationType));
        return new TaxOnLine(policy.taxationType(), policy.taxationRate(), comment);
    }
}
