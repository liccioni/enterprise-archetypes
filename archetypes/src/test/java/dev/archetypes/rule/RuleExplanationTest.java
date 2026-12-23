package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.rule.RuleExplanation.Step;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RuleExplanationTest {

    private static final Rule MEMBER = RuleParser.parse("member", "isMember AND NOT isWeekend");

    @Test
    @DisplayName("explain records one step per term, in the rule's order, with the value it left")
    void recordsOneStepPerTermInOrder() {
        RuleContext facts = RuleContext.named("today").withProposition("isMember", true)
                .withProposition("isWeekend", false);

        RuleExplanation explanation = MEMBER.explain(facts);

        assertThat(explanation.result()).isEqualTo(new Proposition("member", true));
        assertThat(explanation.steps()).containsExactly(
                new Step(1, new PropositionName("isMember"), new Proposition("isMember", true)),
                new Step(2, new PropositionName("isWeekend"), new Proposition("isWeekend", false)),
                new Step(3, Operator.NOT, new Proposition("NOT isWeekend", true)),
                new Step(4, Operator.AND, new Proposition("(isMember AND NOT isWeekend)", true)));
    }

    @Test
    @DisplayName("explain records variables and literals as the variables they stand for")
    void recordsVariablesAndLiterals() {
        Rule rule = RuleParser.parse("tenOrMore", "quantityOrdered >= 10");
        RuleContext facts = RuleContext.named("order").withVariable("quantityOrdered", new BigDecimal("12"));

        RuleExplanation explanation = rule.explain(facts);

        assertThat(explanation.steps()).extracting(Step::value).containsExactly(
                new NumberVariable("quantityOrdered", new BigDecimal("12")),
                new NumberLiteral(new BigDecimal("10")).asVariable(),
                explanation.steps().get(2).value());
        assertThat(((Proposition) explanation.steps().get(2).value()).value()).isTrue();
        assertThat(explanation.steps()).extracting(Step::term).containsExactlyElementsOf(rule.terms());
    }

    @Test
    @DisplayName("explain compares two literals and a date")
    void comparesLiteralsAndDates() {
        Rule rule = RuleParser.parse("early", "10 >= 5 AND orderDate < @2027-01-01T00:00:00Z");
        RuleContext facts = RuleContext.named("order")
                .withDateVariable("orderDate", Instant.parse("2026-12-23T00:00:00Z"));

        RuleExplanation explanation = rule.explain(facts);

        assertThat(explanation.steps()).hasSize(7);
        assertThat(explanation.steps().get(3).value())
                .isEqualTo(new DateVariable("orderDate", Instant.parse("2026-12-23T00:00:00Z")));
        assertThat(explanation.result().value()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"a AND b", "a OR b", "a XOR b", "NOT a", "x = y", "x != y", "x > y", "x < y", "x >= y",
        "x <= y", "(a OR NOT b) XOR x > 3"})
    @DisplayName("explain's result is what evaluate gives, for every operator")
    void resultMatchesEvaluate(String condition) {
        Rule rule = RuleParser.parse("r", condition);
        for (boolean a : new boolean[] {true, false}) {
            for (boolean b : new boolean[] {true, false}) {
                for (int x = 2; x <= 4; x++) {
                    RuleContext facts = RuleContext.named("c").withProposition("a", a).withProposition("b", b)
                            .withVariable("x", BigDecimal.valueOf(x)).withVariable("y", BigDecimal.valueOf(3));
                    assertThat(rule.explain(facts).result()).isEqualTo(rule.evaluate(facts));
                }
            }
        }
    }

    @Test
    @DisplayName("explain fails as evaluate does")
    void throwsAsEvaluateDoes() {
        RuleContext missing = RuleContext.named("today").withProposition("isMember", true);
        assertThatThrownBy(() -> MEMBER.explain(missing)).isInstanceOf(MissingFactException.class);

        Rule rule = RuleParser.parse("tenOrMore", "quantityOrdered >= 10");
        RuleContext wrongKind = RuleContext.named("order").withProposition("quantityOrdered", true);
        String expected = catchMessage(() -> rule.evaluate(wrongKind));
        assertThatThrownBy(() -> rule.explain(wrongKind)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(expected);

        assertThatThrownBy(() -> MEMBER.explain(null)).isInstanceOf(NullPointerException.class).hasMessage("context");
    }

    @Test
    @DisplayName("an explanation's steps can't be changed")
    void stepsAreUnmodifiable() {
        RuleExplanation explanation = MEMBER.explain(RuleContext.named("t").withProposition("isMember", true)
                .withProposition("isWeekend", true));
        assertThatThrownBy(() -> explanation.steps().clear()).isInstanceOf(UnsupportedOperationException.class);
        List<Step> steps = new java.util.ArrayList<>(explanation.steps());
        RuleExplanation copy = new RuleExplanation(explanation.result(), steps);
        steps.clear();
        assertThat(copy.steps()).hasSize(4);
        assertThatThrownBy(() -> new RuleExplanation(null, List.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Step(0, Operator.AND, new Proposition("p", true)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Step(1, null, new Proposition("p", true)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Step(1, Operator.AND, null)).isInstanceOf(NullPointerException.class);
    }

    private static String catchMessage(Runnable action) {
        try {
            action.run();
            throw new AssertionError("expected an exception");
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }
}
