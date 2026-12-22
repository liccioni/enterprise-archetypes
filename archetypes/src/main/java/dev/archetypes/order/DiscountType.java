package dev.archetypes.order;

import dev.archetypes.common.Preconditions;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.util.Objects;
import java.util.Optional;

/**
 * A kind of discount and the rules for when it may be given (§9.17), e.g. 5% off orders of £50 or more.
 *
 * <p>The book's Order holds a {@code discountContext}; here the caller passes the context, so an order needs no
 * extra component that every host would have to store. Arbitrary discounts don't need a type: record them with a
 * {@link DiscountEvent} directly.
 *
 * @param name unique among a {@link DiscountTypes}' types
 * @param eligibility the rules that must hold for the discount to be offered
 * @param discount what is offered
 */
public record DiscountType(String name, RuleSet eligibility, Discount discount) {

    public DiscountType {
        Preconditions.requireNonBlank(name, "name");
        Objects.requireNonNull(eligibility, "eligibility");
        Objects.requireNonNull(discount, "discount");
    }

    /**
     * The discount, if the eligibility rules hold for {@code context}.
     *
     * @throws java.util.NoSuchElementException if a rule names a fact the context lacks
     */
    public Optional<Discount> discountFor(RuleContext context) {
        Objects.requireNonNull(context, "context");
        return eligibility.evaluate(context).value() ? Optional.of(discount) : Optional.empty();
    }
}
