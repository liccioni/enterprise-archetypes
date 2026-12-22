package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ActivityRuleTest {

    private static final Rule OLD_ENOUGH = Rule.builder("oldEnough")
            .variable("customerAge")
            .variable("minimumAge")
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO)
            .build();

    /** Records each context the activity was handed. */
    private static final class SellPolicy implements Activity {
        final List<RuleContext> calls = new ArrayList<>();

        @Override
        public void perform(RuleContext context) {
            calls.add(context);
        }
    }

    private static RuleContext customer(long age, long minimumAge) {
        return RuleContext.named("application")
                .withVariable("customerAge", BigDecimal.valueOf(age))
                .withVariable("minimumAge", BigDecimal.valueOf(minimumAge));
    }

    @Test
    @DisplayName("§12.18 an activity rule needs a rule and an activity, and is named after its rule")
    void requiresRuleAndActivity() {
        assertThatThrownBy(() -> new ActivityRule(null, context -> {}))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("rule");
        assertThatThrownBy(() -> new ActivityRule(OLD_ENOUGH, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("activity");
        assertThat(new ActivityRule(OLD_ENOUGH, context -> {}).name()).isEqualTo("oldEnough");
    }

    @Test
    @DisplayName("§12.18 a true rule runs its activity once, with the context it held for")
    void trueRunsActivityOnce() {
        SellPolicy sellPolicy = new SellPolicy();
        ActivityRule rule = new ActivityRule(OLD_ENOUGH, sellPolicy);
        RuleContext context = customer(30, 18);

        assertThat(rule.evaluate(context)).isEqualTo(new Proposition("oldEnough", true));
        assertThat(sellPolicy.calls).singleElement().isSameAs(context);
    }

    @Test
    @DisplayName("§12.18 a customer exactly at the minimum age passes, so the activity runs")
    void atTheBoundaryRunsActivity() {
        SellPolicy sellPolicy = new SellPolicy();

        assertThat(new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(customer(18, 18)).value()).isTrue();
        assertThat(sellPolicy.calls).hasSize(1);
    }

    @Test
    @DisplayName("§12.17 a fact of the wrong kind is an error, and the activity doesn't run")
    void wrongKindOfFactRunsNothing() {
        SellPolicy sellPolicy = new SellPolicy();
        RuleContext ageAsProposition = RuleContext.named("application")
                .withProposition("customerAge", true)
                .withVariable("minimumAge", BigDecimal.valueOf(18));

        assertThatThrownBy(() -> new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(ageAsProposition))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("customerAge");
        assertThat(sellPolicy.calls).isEmpty();
    }

    @Test
    @DisplayName("§12.18 a false rule gives false and runs nothing")
    void falseRunsNothing() {
        SellPolicy sellPolicy = new SellPolicy();

        assertThat(new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(customer(16, 18)))
                .isEqualTo(new Proposition("oldEnough", false));
        assertThat(sellPolicy.calls).isEmpty();
    }

    @Test
    @DisplayName("§12.16 a missing fact is an error, and the activity doesn't run")
    void missingFactRunsNothing() {
        SellPolicy sellPolicy = new SellPolicy();
        RuleContext noMinimum = RuleContext.named("application").withVariable("customerAge", BigDecimal.TEN);

        assertThatThrownBy(() -> new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(noMinimum))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("minimumAge");
        assertThatThrownBy(() -> new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("context");
        assertThat(sellPolicy.calls).isEmpty();
    }

    @Test
    @DisplayName("§12.18 an exception from the activity reaches the caller unchanged")
    void activityExceptionPropagates() {
        IllegalStateException failure = new IllegalStateException("policy system down");
        ActivityRule rule = new ActivityRule(OLD_ENOUGH, context -> {
            throw failure;
        });

        assertThatThrownBy(() -> rule.evaluate(customer(30, 18))).isSameAs(failure);
    }

    @Test
    @DisplayName("§12.20 an override in the context is the rule set's business: it neither changes nor triggers")
    void contextOverrideIgnored() {
        PartySignature clerk = new PartySignature(new PartyIdentifier("clerk"), Instant.EPOCH, null, null);
        RuleOverride letThrough = new RuleOverride("oldEnough", true, "manager's call", Instant.EPOCH, clerk, null);
        SellPolicy sellPolicy = new SellPolicy();

        assertThat(new ActivityRule(OLD_ENOUGH, sellPolicy)
                        .evaluate(customer(16, 18).withRuleOverride(letThrough))
                        .value())
                .isFalse();
        assertThat(sellPolicy.calls).isEmpty();
    }

    @Property
    void sameResultAsPlainRuleAndRunsExactlyWhenTrue(
            @ForAll @IntRange(min = 0, max = 150) int age, @ForAll @IntRange(min = -2, max = 2) int offset) {
        SellPolicy sellPolicy = new SellPolicy();
        RuleContext context = customer(age, age + offset);

        Proposition result = new ActivityRule(OLD_ENOUGH, sellPolicy).evaluate(context);

        assertThat(result).isEqualTo(OLD_ENOUGH.evaluate(context));
        assertThat(sellPolicy.calls).hasSize(result.value() ? 1 : 0);
    }
}
