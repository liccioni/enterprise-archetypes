package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

class RuleProperties {

    private static final Rule RULE = Rule.builder("r")
            .proposition("p")
            .proposition("q")
            .proposition("r")
            .operator(Operator.OR)
            .operator(Operator.AND)
            .build();

    @Property
    void evaluatesLikeJava(@ForAll boolean p, @ForAll boolean q, @ForAll boolean r) {
        RuleContext context = RuleContext.named("c")
                .withProposition("p", p)
                .withProposition("q", q)
                .withProposition("r", r);

        assertThat(RULE.evaluate(context).value()).isEqualTo(p && (q || r));
    }

    @Property
    void literalActsLikeContextVariable(@ForAll BigDecimal x, @ForAll BigDecimal n, @ForAll Operator operator) {
        Assume.that(operator.isQuantifier());
        Rule withLiteral = Rule.builder("r").variable("x").number(n).operator(operator).build();
        Rule withVariable = Rule.builder("r").variable("x").variable("n").operator(operator).build();
        RuleContext context = RuleContext.named("c").withVariable("x", x).withVariable("n", n);

        assertThat(withLiteral.evaluate(context)).isEqualTo(withVariable.evaluate(context));
    }
}
