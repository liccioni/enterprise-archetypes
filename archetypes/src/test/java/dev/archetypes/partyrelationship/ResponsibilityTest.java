package dev.archetypes.partyrelationship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResponsibilityTest {

    static RuleSet rules(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse(name, condition));
    }

    private static final Responsibility TIMESHEETS = new Responsibility("Keep timesheets", "every Friday",
            rules("on time", "timesheetsLate = 0"), null);

    private static RuleContext late(int count) {
        return RuleContext.named("week").withVariable("timesheetsLate", BigDecimal.valueOf(count));
    }

    @Test
    @DisplayName("§5.8 a responsibility is fulfilled when its conditions of satisfaction hold")
    void satisfiedWhenConditionsHold() {
        assertThat(TIMESHEETS.isSatisfiedBy(late(0))).isTrue();
        assertThat(TIMESHEETS.isSatisfiedBy(late(1))).isFalse();
    }

    @Test
    @DisplayName("§5.8 a responsibility with no conditions of satisfaction can't be assessed")
    void noConditionsCantBeAssessed() {
        Responsibility vague = new Responsibility("Be helpful", null);

        assertThatThrownBy(() -> vague.isSatisfiedBy(late(0)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("can't be assessed");
    }

    @Test
    void assessingNeedsAnOutcome() {
        assertThatThrownBy(() -> TIMESHEETS.isSatisfiedBy(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void needsAName() {
        assertThatThrownBy(() -> new Responsibility(null, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Responsibility(" ", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void descriptionIsAbsentOrSaysSomething() {
        assertThat(new Responsibility("Keep timesheets", null).description()).isNull();
        assertThatThrownBy(() -> new Responsibility("Keep timesheets", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("two responsibilities with the same name but different rules are different")
    void equalityComparesTheRules() {
        Responsibility stricter = new Responsibility("Keep timesheets", "every Friday",
                rules("on time", "timesheetsLate <= 0"), null);

        assertThat(stricter).isNotEqualTo(TIMESHEETS);
        assertThat(new Responsibility("Keep timesheets", "every Friday", rules("on time", "timesheetsLate = 0"), null))
                .isEqualTo(TIMESHEETS);
    }
}
