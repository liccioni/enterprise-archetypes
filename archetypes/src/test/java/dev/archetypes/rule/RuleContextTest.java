package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleContextTest {

    private static final Instant WHEN = Instant.parse("2026-11-19T10:00:00Z");
    private static final PartySignature CLERK = new PartySignature(new PartyIdentifier("clerk"), WHEN, null, null);

    private static RuleOverride override(String ruleName) {
        return new RuleOverride(ruleName, true, "because", WHEN, CLERK, List.of());
    }

    @Test
    @DisplayName("§12.15 a context holds the facts a rule is evaluated against")
    void holdsFacts() {
        RuleContext context = RuleContext.named("check-in")
                .withProposition("passengerIsEconomy", true)
                .withVariable("baggageWeight", new BigDecimal("7"))
                .withDateVariable("departure", WHEN);

        assertThat(context.name()).isEqualTo("check-in");
        assertThat(context.findElement("passengerIsEconomy")).contains(new Proposition("passengerIsEconomy", true));
        assertThat(context.findElement("baggageWeight")).contains(new NumberVariable("baggageWeight", new BigDecimal("7")));
        assertThat(context.findElement("departure")).contains(new DateVariable("departure", WHEN));
        assertThat(context.findElement("unknown")).isEmpty();
    }

    @Test
    @DisplayName("§12.15 a context holds a fact once")
    void rejectsDuplicateFact() {
        RuleContext context = RuleContext.named("c").withProposition("a", true);
        assertThatThrownBy(() -> context.withProposition("a", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a");
        assertThatThrownBy(() -> context.withVariable("a", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§12.15 a context holds overrides raised in it, at most one per rule")
    void holdsOverrides() {
        RuleContext context = RuleContext.named("c").withRuleOverride(override("adult"));

        assertThat(context.findRuleOverride("adult")).contains(override("adult"));
        assertThat(context.findRuleOverride("other")).isEmpty();
        assertThatThrownBy(() -> context.withRuleOverride(override("adult")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("adult");
    }

    @Test
    @DisplayName("§12.15 contexts can be combined")
    void appends() {
        RuleContext first = RuleContext.named("first").withProposition("a", true).withRuleOverride(override("r1"));
        RuleContext second = RuleContext.named("second").withVariable("w", BigDecimal.TEN).withRuleOverride(override("r2"));

        RuleContext combined = first.append(second);

        assertThat(combined.name()).isEqualTo("first");
        assertThat(combined.findElement("a")).isPresent();
        assertThat(combined.findElement("w")).isPresent();
        assertThat(combined.findRuleOverride("r1")).isPresent();
        assertThat(combined.findRuleOverride("r2")).isPresent();
        assertThatThrownBy(() -> first.append(RuleContext.named("clash").withProposition("a", false)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> first.append(RuleContext.named("clash").withRuleOverride(override("r1"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§12.15 a context is immutable")
    void isImmutable() {
        RuleContext original = RuleContext.named("c");
        RuleContext added = original.withProposition("a", true);

        assertThat(original.elements()).isEmpty();
        assertThat(added.elements()).hasSize(1);
        assertThatThrownBy(() -> added.elements().add(new Proposition("b", true)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(new RuleContext("c", null, null).ruleOverrides()).isEmpty();
    }
}
