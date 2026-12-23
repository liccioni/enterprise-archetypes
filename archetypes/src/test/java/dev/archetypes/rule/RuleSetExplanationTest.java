package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.rule.RuleSetExplanation.RuleOutcome;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleSetExplanationTest {

    private static final Instant WHEN = Instant.parse("2026-12-23T10:00:00Z");
    private static final PartySignature CLERK = new PartySignature(new PartyIdentifier("clerk"), WHEN, null, null);
    private static final Rule HAS_TICKET = Rule.builder("hasTicket").proposition("ticket").build();
    private static final Rule HAS_PASSPORT = Rule.builder("hasPassport").proposition("passport").build();
    private static final RuleSet BOARDING = RuleSet.of("boarding", HAS_TICKET, HAS_PASSPORT);

    private static RuleOverride override(String ruleName, boolean value, String why) {
        return new RuleOverride(ruleName, value, why, WHEN, CLERK, List.of());
    }

    @Test
    @DisplayName("explain gives one outcome per rule, in the set's order, each with its explanation")
    void oneOutcomePerRuleInOrder() {
        RuleContext facts = RuleContext.named("gate").withProposition("ticket", true)
                .withProposition("passport", false);

        RuleSetExplanation explanation = BOARDING.explain(facts);

        assertThat(explanation.result()).isEqualTo(new Proposition("boarding", false));
        assertThat(explanation.outcomes()).extracting(RuleOutcome::ruleName).containsExactly("hasTicket",
                "hasPassport");
        assertThat(explanation.outcomes()).extracting(RuleOutcome::value).containsExactly(true, false);
        assertThat(explanation.outcomes().get(0).override()).isNull();
        assertThat(explanation.outcomes().get(0).explanation()).isEqualTo(HAS_TICKET.explain(facts));
    }

    @Test
    @DisplayName("§12.20 an overridden rule is not evaluated, so its facts may be missing")
    void anOverriddenRuleIsNotEvaluated() {
        RuleOverride waived = override("hasPassport", true, "diplomat");
        RuleSet set = BOARDING.withRuleOverride(waived);

        RuleSetExplanation explanation = set.explain(RuleContext.named("gate").withProposition("ticket", true));

        RuleOutcome passport = explanation.outcomes().get(1);
        assertThat(passport.value()).isTrue();
        assertThat(passport.override()).isEqualTo(waived);
        assertThat(passport.explanation()).isNull();
        assertThat(explanation.result().value()).isTrue();
    }

    @Test
    @DisplayName("the context's override wins over the set's")
    void contextOverrideWinsOverTheSets() {
        RuleOverride setOne = override("hasPassport", true, "diplomat");
        RuleOverride contextOne = override("hasPassport", false, "flagged today");
        RuleContext facts = RuleContext.named("gate").withProposition("ticket", true).withRuleOverride(contextOne);

        RuleOutcome passport = BOARDING.withRuleOverride(setOne).explain(facts).outcomes().get(1);

        assertThat(passport.override()).isEqualTo(contextOne);
        assertThat(passport.value()).isFalse();
    }

    @Test
    @DisplayName("§12.16 a missing fact in any rule not overridden is an error, whatever the order")
    void aMissingFactInAnyUnoverriddenRuleThrows() {
        RuleContext noPassport = RuleContext.named("gate").withProposition("ticket", false);
        assertThatThrownBy(() -> BOARDING.explain(noPassport)).isInstanceOf(MissingFactException.class);
        assertThatThrownBy(() -> BOARDING.explain(null)).isInstanceOf(NullPointerException.class)
                .hasMessage("context");
    }

    @Test
    @DisplayName("explain's result is what evaluate gives")
    void resultMatchesEvaluate() {
        for (boolean ticket : new boolean[] {true, false}) {
            for (boolean passport : new boolean[] {true, false}) {
                RuleContext facts = RuleContext.named("gate").withProposition("ticket", ticket)
                        .withProposition("passport", passport);
                assertThat(BOARDING.explain(facts).result()).isEqualTo(BOARDING.evaluate(facts));
            }
        }
    }

    @Test
    @DisplayName("an explanation's outcomes can't be changed, and an outcome is checked")
    void outcomesAreUnmodifiableAndChecked() {
        RuleContext facts = RuleContext.named("gate").withProposition("ticket", true).withProposition("passport",
                true);
        RuleSetExplanation explanation = BOARDING.explain(facts);
        assertThatThrownBy(() -> explanation.outcomes().clear()).isInstanceOf(UnsupportedOperationException.class);
        List<RuleOutcome> outcomes = new ArrayList<>(explanation.outcomes());
        RuleSetExplanation copy = new RuleSetExplanation(explanation.result(), outcomes);
        outcomes.clear();
        assertThat(copy.outcomes()).hasSize(2);
        assertThatThrownBy(() -> new RuleSetExplanation(null, List.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RuleOutcome(" ", true, null, HAS_TICKET.explain(facts)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RuleOutcome("hasTicket", true, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RuleOutcome("hasTicket", true, override("hasTicket", true, "x"),
                HAS_TICKET.explain(facts))).isInstanceOf(IllegalArgumentException.class);
    }
}
