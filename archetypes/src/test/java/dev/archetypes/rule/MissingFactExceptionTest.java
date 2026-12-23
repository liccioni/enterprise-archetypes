package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class MissingFactExceptionTest {

    private static final Rule ADULT = RuleParser.parse("adult", "age >= 18");

    @Test
    void aRuleNamingAnAbsentFactThrowsMissingFact() {
        assertThatThrownBy(() -> ADULT.evaluate(RuleContext.named("alice")))
                .isInstanceOf(MissingFactException.class)
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("context alice has no fact named age")
                .satisfies(e -> assertThat(((MissingFactException) e).factName()).isEqualTo("age"));
    }

    @Test
    void aRuleSetPassesTheMissingFactOn() {
        assertThatThrownBy(() -> RuleSet.of("hiring", ADULT).evaluate(RuleContext.named("alice")))
                .isInstanceOf(MissingFactException.class)
                .satisfies(e -> assertThat(((MissingFactException) e).factName()).isEqualTo("age"));
    }
}
