package dev.archetypes.inventory;

import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.List;
import java.util.Objects;

/**
 * The rules that say when an entry's stock needs reordering (§8.5, Figure 8.5).
 *
 * <p>The rules are evaluated by {@link Inventory#needsRestock} against the restock context, the caller's context and
 * three facts the inventory supplies: {@link #NUMBER_AVAILABLE}, {@link #NUMBER_RESERVED} and
 * {@link #QUANTITY_ON_ORDER}, so a rule can weigh what is already on order.
 *
 * @param restockRules rules that must all hold for the stock to need reordering
 * @param restockContext the business's levels for this product type, e.g. a reorder level and an optimal level; it
 *     can't hold a fact the inventory supplies
 */
public record RestockPolicy(RuleSet restockRules, RuleContext restockContext) {

    /** Instances in stock and unreserved. */
    public static final String NUMBER_AVAILABLE = "numberAvailable";

    /** Instances in stock and reserved. */
    public static final String NUMBER_RESERVED = "numberReserved";

    /** Items still to come on outstanding purchase orders. */
    public static final String QUANTITY_ON_ORDER = "quantityOnOrder";

    static final List<String> SUPPLIED_FACTS = List.of(NUMBER_AVAILABLE, NUMBER_RESERVED, QUANTITY_ON_ORDER);

    public RestockPolicy {
        Objects.requireNonNull(restockRules, "restockRules");
        Objects.requireNonNull(restockContext, "restockContext");
        for (String fact : SUPPLIED_FACTS) {
            if (restockContext.findElement(fact).isPresent()) {
                throw new IllegalArgumentException(
                        "§8.5 the restock context can't hold " + fact + ", which the inventory supplies");
            }
        }
    }
}
