package dev.archetypes.inventory;

import static dev.archetypes.inventory.Fixtures.WIDGET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RestockPolicyTest {

    /** Reorder when fewer than the reorder level are available and nothing is already on order. */
    static final RuleSet BELOW_REORDER_LEVEL = RuleSet.of("below reorder level",
            Rule.builder("low")
                    .variable(RestockPolicy.NUMBER_AVAILABLE)
                    .variable("reorderLevel")
                    .operator(Operator.LESS_THAN)
                    .build(),
            Rule.builder("none on order")
                    .variable(RestockPolicy.QUANTITY_ON_ORDER)
                    .number(0)
                    .operator(Operator.EQUAL_TO)
                    .build());

    static final RuleContext LEVELS = RuleContext.named("widget levels")
            .withVariable("reorderLevel", BigDecimal.valueOf(10))
            .withVariable("optimalLevel", BigDecimal.valueOf(50));

    @Test
    @DisplayName("§8.5 a restock policy has rules and a context of levels")
    void policyHoldsRulesAndContext() {
        RestockPolicy policy = new RestockPolicy(BELOW_REORDER_LEVEL, LEVELS);
        assertThat(policy.restockRules()).isEqualTo(BELOW_REORDER_LEVEL);
        assertThat(policy.restockContext()).isEqualTo(LEVELS);
        assertThatThrownBy(() -> new RestockPolicy(null, LEVELS)).isInstanceOf(NullPointerException.class)
                .hasMessage("restockRules");
        assertThatThrownBy(() -> new RestockPolicy(BELOW_REORDER_LEVEL, null))
                .isInstanceOf(NullPointerException.class).hasMessage("restockContext");
    }

    @Test
    @DisplayName("§8.5 a restock context can't hold the facts the inventory supplies")
    void contextCantShadowSuppliedFacts() {
        for (String fact : new String[] {
                RestockPolicy.NUMBER_AVAILABLE, RestockPolicy.NUMBER_RESERVED, RestockPolicy.QUANTITY_ON_ORDER}) {
            RuleContext shadowing = LEVELS.withVariable(fact, BigDecimal.ONE);
            assertThatThrownBy(() -> new RestockPolicy(BELOW_REORDER_LEVEL, shadowing))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("§8.5")
                    .hasMessageContaining(fact);
        }
    }

    @Test
    @DisplayName("§8.5 an entry may have a restock policy")
    void entryMayHavePolicy() {
        RestockPolicy policy = new RestockPolicy(BELOW_REORDER_LEVEL, LEVELS);
        assertThat(new InventoryEntry(WIDGET, null, null, policy).restockPolicy()).isEqualTo(policy);
        assertThat(new InventoryEntry(WIDGET, null, null).restockPolicy()).isNull();
        assertThat(new InventoryEntry(WIDGET).restockPolicy()).isNull();
    }
}
