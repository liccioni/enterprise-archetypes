package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleSetTest {

    private static final Instant WHEN = Instant.parse("2026-11-19T10:00:00Z");
    private static final PartySignature CLERK = new PartySignature(new PartyIdentifier("clerk"), WHEN, null, null);

    private static final Rule HAS_TICKET = Rule.builder("hasTicket").proposition("ticket").build();
    private static final Rule HAS_PASSPORT = Rule.builder("hasPassport").proposition("passport").build();
    private static final RuleSet BOARDING = RuleSet.of("boarding", HAS_TICKET, HAS_PASSPORT);

    private static RuleContext facts(boolean ticket, boolean passport) {
        return RuleContext.named("gate").withProposition("ticket", ticket).withProposition("passport", passport);
    }

    private static RuleOverride override(String ruleName, boolean value) {
        return new RuleOverride(ruleName, value, "supervisor's call", WHEN, CLERK, List.of());
    }

    @Test
    @DisplayName("§12.19 a rule set is true only when every rule is")
    void trueOnlyWhenEveryRuleIs() {
        assertThat(BOARDING.evaluate(facts(true, true))).isEqualTo(new Proposition("boarding", true));
        assertThat(BOARDING.evaluate(facts(true, false)).value()).isFalse();
        assertThat(BOARDING.evaluate(facts(false, true)).value()).isFalse();
    }

    @Test
    @DisplayName("§12.16 a missing fact is an error even behind a false rule, in any order")
    void missingFactIsAnErrorWhateverTheOrder() {
        RuleContext noPassportFact = RuleContext.named("gate").withProposition("ticket", false);

        assertThatThrownBy(() -> RuleSet.of("boarding", HAS_TICKET, HAS_PASSPORT).evaluate(noPassportFact))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("passport");
        assertThatThrownBy(() -> RuleSet.of("boarding", HAS_PASSPORT, HAS_TICKET).evaluate(noPassportFact))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("passport");
    }

    @Test
    @DisplayName("§12.19 a rule set has no duplicate rules")
    void rejectsDuplicateAndMissingRules() {
        Rule otherHasTicket = Rule.builder("hasTicket").proposition("boardingPass").build();
        assertThatThrownBy(() -> RuleSet.of("boarding", HAS_TICKET, otherHasTicket))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hasTicket");
        assertThatThrownBy(() -> RuleSet.of("boarding")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RuleSet("boarding", null, List.of())).isInstanceOf(NullPointerException.class);
        assertThat(new RuleSet("boarding", Set.of(HAS_TICKET), null).ruleOverrides()).isEmpty();
    }

    @Test
    @DisplayName("§12.20 an override replaces a rule's result")
    void setOverrideReplacesResult() {
        RuleSet overridden = BOARDING.withRuleOverride(override("hasPassport", true));

        assertThat(overridden.evaluate(facts(true, false)).value()).isTrue();
        assertThat(BOARDING.ruleOverrides()).isEmpty();
    }

    @Test
    @DisplayName("§12.20 an overridden rule needs no facts")
    void overriddenRuleIsNotEvaluated() {
        RuleSet overridden = BOARDING.withRuleOverride(override("hasPassport", true));
        RuleContext ticketOnly = RuleContext.named("gate").withProposition("ticket", true);

        assertThat(overridden.evaluate(ticketOnly).value()).isTrue();
    }

    @Test
    @DisplayName("§12.15 an override raised in the context wins")
    void contextOverrideWins() {
        RuleSet setSaysYes = BOARDING.withRuleOverride(override("hasPassport", true));
        RuleContext contextSaysNo = facts(true, true).withRuleOverride(override("hasPassport", false));

        assertThat(setSaysYes.evaluate(contextSaysNo).value()).isFalse();
        assertThat(BOARDING.evaluate(facts(true, false).withRuleOverride(override("hasPassport", true))).value())
                .isTrue();
    }

    @Test
    @DisplayName("§12.20 a set's overrides name its own rules, once each")
    void rejectsStrayOrDuplicateSetOverrides() {
        assertThatThrownBy(() -> BOARDING.withRuleOverride(override("hasVisa", true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hasVisa");
        RuleSet once = BOARDING.withRuleOverride(override("hasPassport", true));
        assertThatThrownBy(() -> once.withRuleOverride(override("hasPassport", false)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hasPassport");
    }

    @Test
    @DisplayName("§12.15 a context override for a rule outside the set is ignored")
    void ignoresContextOverridesForOtherRules() {
        RuleContext context = facts(true, false).withRuleOverride(override("hasVisa", true));

        assertThat(BOARDING.evaluate(context).value()).isFalse();
    }
}
