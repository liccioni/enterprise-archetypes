package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;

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
}
