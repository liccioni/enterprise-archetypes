package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleTest {

    /** §12.16's suitable-for-upgrade rule, in Reverse Polish Notation. */
    static final Rule UPGRADE = Rule.builder("suitableForUpgrade")
            .proposition("passengerIsEconomy")
            .proposition("passengerIsGoldCardHolder")
            .proposition("passengerIsSilverCardHolder")
            .operator(Operator.OR)
            .operator(Operator.AND)
            .variable("passengerCarryOnBaggageWeightKg")
            .variable("carryOnBaggageAllowanceKg")
            .operator(Operator.LESS_THAN_OR_EQUAL_TO)
            .operator(Operator.AND)
            .proposition("passengerDressIsSmart")
            .operator(Operator.AND)
            .build();

    private static RuleContext passenger(boolean gold, boolean silver, String weightKg, boolean smart) {
        return RuleContext.named("passenger")
                .withProposition("passengerIsEconomy", true)
                .withProposition("passengerIsGoldCardHolder", gold)
                .withProposition("passengerIsSilverCardHolder", silver)
                .withVariable("passengerCarryOnBaggageWeightKg", new BigDecimal(weightKg))
                .withVariable("carryOnBaggageAllowanceKg", new BigDecimal("8"))
                .withProposition("passengerDressIsSmart", smart);
    }

    private static PropositionName p(String name) {
        return new PropositionName(name);
    }

    private static VariableName v(String name) {
        return new VariableName(name);
    }

    @Test
    @DisplayName("§12.16 the upgrade rule")
    void upgradeRule() {
        Proposition result = UPGRADE.evaluate(passenger(true, false, "7", true));
        assertThat(result).isEqualTo(new Proposition("suitableForUpgrade", true));

        assertThat(UPGRADE.evaluate(passenger(false, true, "7", true)).value()).isTrue();
        assertThat(UPGRADE.evaluate(passenger(true, false, "8.0", true)).value()).isTrue();
        assertThat(UPGRADE.evaluate(passenger(true, false, "9", true)).value()).isFalse();
        assertThat(UPGRADE.evaluate(passenger(false, false, "7", true)).value()).isFalse();
        assertThat(UPGRADE.evaluate(passenger(true, true, "7", false)).value()).isFalse();
    }

    @Test
    @DisplayName("§12.16 a rule holds no values")
    void holdsOnlyNames() {
        assertThat(UPGRADE.terms()).containsExactly(
                p("passengerIsEconomy"), p("passengerIsGoldCardHolder"), p("passengerIsSilverCardHolder"),
                Operator.OR, Operator.AND, v("passengerCarryOnBaggageWeightKg"), v("carryOnBaggageAllowanceKg"),
                Operator.LESS_THAN_OR_EQUAL_TO, Operator.AND, p("passengerDressIsSmart"), Operator.AND);
    }

    @Test
    @DisplayName("§12.16 a rule is in Reverse Polish Notation")
    void rejectsMalformedRules() {
        List<List<RuleTerm>> malformed = List.of(
                List.of(Operator.AND),
                List.of(p("a"), p("b")),
                List.of(p("a"), p("b"), Operator.AND, p("c")),
                List.of(v("w"), v("x"), Operator.AND),
                List.of(p("a"), p("b"), Operator.LESS_THAN),
                List.of(v("w")),
                List.of(v("w"), Operator.NOT),
                List.of());
        for (List<RuleTerm> terms : malformed) {
            assertThatThrownBy(() -> new Rule("r", terms)).as("%s", terms).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> new Rule("r", List.of(p("a"), Operator.AND)))
                .hasMessageContaining("position 2");
    }

    @Test
    @DisplayName("§12.16 a rule has a name and no null terms")
    void requiresNameAndTerms() {
        assertThatThrownBy(() -> new Rule(" ", List.of(p("a")))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rule("r", null)).isInstanceOf(NullPointerException.class).hasMessage("terms");
        assertThatThrownBy(() -> new PropositionName(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VariableName(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§12.16 a rule assumes no value for a missing fact")
    void missingFactIsAnError() {
        RuleContext context = RuleContext.named("passenger")
                .withProposition("passengerIsEconomy", true)
                .withProposition("passengerIsGoldCardHolder", true)
                .withProposition("passengerIsSilverCardHolder", false)
                .withVariable("passengerCarryOnBaggageWeightKg", new BigDecimal("7"))
                .withVariable("carryOnBaggageAllowanceKg", new BigDecimal("8"));

        assertThatThrownBy(() -> UPGRADE.evaluate(context))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("passengerDressIsSmart");
    }

    @Test
    @DisplayName("§12.17 a fact must be the kind the rule expects")
    void wrongKindIsAnError() {
        Rule rule = new Rule("r", List.of(p("passengerIsEconomy")));
        RuleContext context = RuleContext.named("c").withVariable("passengerIsEconomy", BigDecimal.ONE);

        assertThatThrownBy(() -> rule.evaluate(context))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("passengerIsEconomy");

        Rule compares = new Rule("r", List.of(v("x"), v("y"), Operator.EQUAL_TO));
        assertThatThrownBy(() -> compares.evaluate(RuleContext.named("c").withProposition("x", true)
                        .withVariable("y", BigDecimal.ONE)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("x");
    }

    @Test
    @DisplayName("§12.13 XOR holds when exactly one side holds")
    void xor() {
        Rule rule = Rule.builder("r").proposition("a").proposition("b").operator(Operator.XOR).build();

        for (boolean a : List.of(true, false)) {
            for (boolean b : List.of(true, false)) {
                assertThat(rule.evaluate(RuleContext.named("c").withProposition("a", a).withProposition("b", b))
                        .value()).as("%s XOR %s", a, b).isEqualTo(a != b);
            }
        }
    }

    @Test
    @DisplayName("§12.13 NOT takes one proposition")
    void not() {
        Rule rule = Rule.builder("r").proposition("a").operator(Operator.NOT).build();

        assertThat(rule.evaluate(RuleContext.named("c").withProposition("a", true)).value()).isFalse();
        assertThat(rule.evaluate(RuleContext.named("c").withProposition("a", false)).value()).isTrue();
    }

    private static final Rule TEN_OR_MORE = Rule.builder("tenOrMore")
            .variable("quantityOrdered").number(10).operator(Operator.GREATER_THAN_OR_EQUAL_TO).build();

    private static RuleContext ordered(String quantity) {
        return RuleContext.named("order").withVariable("quantityOrdered", new BigDecimal(quantity));
    }

    @Test
    @DisplayName("extension: a number literal holds the threshold, so the context doesn't")
    void numberLiteral() {
        assertThat(TEN_OR_MORE.evaluate(ordered("12"))).isEqualTo(new Proposition("tenOrMore", true));
        assertThat(TEN_OR_MORE.evaluate(ordered("10.00")).value()).isTrue();
        assertThat(TEN_OR_MORE.evaluate(ordered("9")).value()).isFalse();
        assertThat(TEN_OR_MORE.terms()).containsExactly(
                v("quantityOrdered"), new NumberLiteral(BigDecimal.TEN), Operator.GREATER_THAN_OR_EQUAL_TO);
    }

    @Test
    @DisplayName("extension: a date literal compared with a date variable")
    void dateLiteral() {
        Instant cutOff = Instant.parse("2026-12-31T00:00:00Z");
        Rule beforeCutOff = Rule.builder("beforeCutOff")
                .variable("orderedAt").date(cutOff).operator(Operator.LESS_THAN).build();

        assertThat(beforeCutOff.evaluate(RuleContext.named("c")
                .withDateVariable("orderedAt", Instant.parse("2026-12-04T11:00:00Z"))).value()).isTrue();
        assertThat(beforeCutOff.evaluate(RuleContext.named("c").withDateVariable("orderedAt", cutOff)).value())
                .isFalse();
    }

    @Test
    @DisplayName("extension: a literal is never a proposition")
    void literalIsNotAProposition() {
        NumberLiteral ten = new NumberLiteral(BigDecimal.TEN);
        assertThatThrownBy(() -> new Rule("r", List.of(p("a"), ten, Operator.AND)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("AND at position 3");
        assertThatThrownBy(() -> new Rule("r", List.of(ten, Operator.NOT)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("NOT at position 2");
        assertThatThrownBy(() -> new Rule("r", List.of(ten)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("exactly one proposition");
    }

    @Test
    @DisplayName("extension: two literals of different kinds are refused when the rule is built")
    void mixedLiteralsRefused() {
        assertThatThrownBy(() -> Rule.builder("r").number(10).date(Instant.EPOCH).operator(Operator.EQUAL_TO).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("EQUAL_TO at position 3")
                .hasMessageContaining("different kinds");
        assertThat(Rule.builder("r").number(10).number(9).operator(Operator.GREATER_THAN).build()
                .evaluate(RuleContext.named("c")).value()).isTrue();
    }

    @Test
    @DisplayName("extension: a number literal against a date variable fails at evaluation")
    void literalAgainstWrongKindOfVariable() {
        RuleContext dated = RuleContext.named("c").withDateVariable("quantityOrdered", Instant.EPOCH);
        assertThatThrownBy(() -> TEN_OR_MORE.evaluate(dated))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("different kinds");
    }
}
