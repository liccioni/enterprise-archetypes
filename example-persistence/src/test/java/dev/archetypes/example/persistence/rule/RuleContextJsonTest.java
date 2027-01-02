package dev.archetypes.example.persistence.rule;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleOverride;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleContextJsonTest {

    private static final Instant WHEN = Instant.parse("2026-07-01T12:00:00.123456789Z");

    @Test
    void roundTripsEveryKindOfElementAndAnOverride() {
        PartySignature raisedBy = new PartySignature(new PartyIdentifier("alice"), WHEN, "asked", null);
        RuleContext context = RuleContext.named("reserving")
                .withProposition("isMember", true)
                .withProposition("onStopList", false)
                .withVariable("age", new BigDecimal("30.50"))
                .withDateVariable("today", WHEN)
                .withRuleOverride(new RuleOverride("isAdult", true, "placement", WHEN, raisedBy, List.of(raisedBy)));

        RuleContext back = RuleContextJson.fromJson(RuleContextJson.toJson(context));

        assertThat(back).isEqualTo(context);
        assertSameFields(back, context);
        assertThat(((dev.archetypes.rule.NumberVariable) back.findElement("age").orElseThrow()).value())
                .hasToString("30.50");
    }

    @Test
    void roundTripsAnEmptyContext() {
        RuleContext context = RuleContext.named("none");

        assertThat(RuleContextJson.fromJson(RuleContextJson.toJson(context))).isEqualTo(context);
    }

    @Test
    void refusesAnUnknownElementType() {
        assertThatThrownBy(() -> RuleContextJson.fromJson(
                        "{\"name\":\"x\",\"elements\":[{\"type\":\"colour\",\"name\":\"c\"}],\"ruleOverrides\":[]}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("colour");
    }
}
