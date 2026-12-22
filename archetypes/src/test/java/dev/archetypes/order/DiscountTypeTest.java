package dev.archetypes.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DiscountTypeTest {

    static final Discount FIVE_PERCENT = new PercentageDiscount(new BigDecimal("5"), "spend £50 or more");
    static final DiscountType SPEND_FIFTY = new DiscountType("spend fifty", RuleSet.of("spend fifty",
            Rule.builder("fiftyOrMore").variable("orderValue").number(50)
                    .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build()), FIVE_PERCENT);
    static final DiscountType TRADE = new DiscountType("trade", RuleSet.of("trade",
            Rule.builder("tradeCustomer").proposition("hasTradeAccount").build()),
            new PercentageDiscount(BigDecimal.TEN, "trade customer"));

    static RuleContext context(String orderValue, boolean trade) {
        return RuleContext.named("order").withVariable("orderValue", new BigDecimal(orderValue))
                .withProposition("hasTradeAccount", trade);
    }

    @Test
    @DisplayName("§9.17 a discount type offers its discount when its rules hold for the context")
    void eligibility() {
        assertThat(SPEND_FIFTY.discountFor(context("60", false))).contains(FIVE_PERCENT);
        assertThat(SPEND_FIFTY.discountFor(context("50", false))).contains(FIVE_PERCENT);
        assertThat(SPEND_FIFTY.discountFor(context("49.99", false))).isEmpty();
    }

    @Test
    @DisplayName("§9.17 a rule naming a fact the context lacks is an error, not a refusal")
    void missingFact() {
        assertThatThrownBy(() -> SPEND_FIFTY.discountFor(RuleContext.named("empty")))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("orderValue");
    }

    @Test
    @DisplayName("§9.17 a discount type needs a name, eligibility rules and a discount")
    void requiredFields() {
        assertThatThrownBy(() -> new DiscountType(" ", SPEND_FIFTY.eligibility(), FIVE_PERCENT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DiscountType("x", null, FIVE_PERCENT))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("eligibility");
        assertThatThrownBy(() -> new DiscountType("x", SPEND_FIFTY.eligibility(), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("discount");
        assertThatThrownBy(() -> SPEND_FIFTY.discountFor(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("context");
    }

    @Test
    @DisplayName("§9.17 the discount types are kept by name, and offer every discount the context earns")
    void registry() {
        DiscountTypes types = new DiscountTypes();
        types.addDiscountType(SPEND_FIFTY);
        types.addDiscountType(TRADE);

        assertThat(types.discountTypes()).containsExactly(SPEND_FIFTY, TRADE);
        assertThat(types.findDiscountType("trade")).contains(TRADE);
        assertThat(types.discountsFor(context("60", true)))
                .containsExactly(FIVE_PERCENT, TRADE.discount());
        assertThat(types.discountsFor(context("10", false))).isEmpty();

        assertThat(types.removeDiscountType("trade")).isTrue();
        assertThat(types.removeDiscountType("trade")).isFalse();
        assertThat(types.findDiscountType("trade")).isEmpty();
    }

    @Test
    @DisplayName("§9.17 two discount types can't share a name")
    void uniqueNames() {
        DiscountTypes types = new DiscountTypes();
        types.addDiscountType(SPEND_FIFTY);
        assertThatThrownBy(() -> types.addDiscountType(new DiscountType("spend fifty", TRADE.eligibility(),
                        FIVE_PERCENT)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("spend fifty");
        assertThatThrownBy(() -> types.addDiscountType(null)).isInstanceOf(NullPointerException.class);
    }
}
