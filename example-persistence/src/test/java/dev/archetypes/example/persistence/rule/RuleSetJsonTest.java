package dev.archetypes.example.persistence.rule;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.party.PartyAuthentication;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleOverride;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleSetJsonTest {

    static final Instant WHEN = Instant.parse("2026-07-01T12:00:00.123456789Z");

    /** The volume discount, plus a rule with propositions and every kind of operator term, and an override. */
    static RuleSet volumeDiscount() {
        Rule tenOrMore = Rule.builder("tenOrMore")
                .variable("quantityOrdered").variable("volumeThreshold")
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build();
        Rule tradeCustomer = Rule.builder("tradeCustomer")
                .proposition("hasTradeAccount").proposition("onStopList").operator(Operator.NOT)
                .operator(Operator.AND).build();
        PartySignature raisedBy = new PartySignature(new PartyIdentifier("alice"), WHEN, "asked by customer", null);
        PartySignature manager = new PartySignature(new PartyIdentifier("manager"), WHEN.plusSeconds(60), null, null);
        return new RuleSet("volume discount", new java.util.LinkedHashSet<>(List.of(tenOrMore, tradeCustomer)),
                List.of(new RuleOverride("tradeCustomer", true, "valued customer", WHEN, raisedBy,
                        List.of(manager, raisedBy))));
    }

    static RuleContext ordering(int quantity) {
        return RuleContext.named("order")
                .withVariable("quantityOrdered", BigDecimal.valueOf(quantity))
                .withVariable("volumeThreshold", BigDecimal.TEN)
                .withProposition("hasTradeAccount", false)
                .withProposition("onStopList", false);
    }

    @Test
    void roundTripsEveryField() {
        RuleSet rules = volumeDiscount();

        RuleSet back = RuleSetJson.fromJson(RuleSetJson.toJson(rules));

        assertThat(back).isEqualTo(rules);
        assertSameFields(back, rules);
        assertThat(back.rules()).containsExactlyElementsOf(rules.rules());
    }

    @Test
    void evaluatesTheSameAfterTheRoundTrip() {
        RuleSet rules = volumeDiscount();
        RuleSet back = RuleSetJson.fromJson(RuleSetJson.toJson(rules));

        for (int quantity : new int[] {1, 9, 10, 12}) {
            assertThat(back.evaluate(ordering(quantity))).isEqualTo(rules.evaluate(ordering(quantity)));
        }
        assertThat(back.evaluate(ordering(12)).value()).isTrue();
        assertThat(back.evaluate(ordering(9)).value()).isFalse();
    }

    @Test
    void roundTripsLiteralsKeepingScaleAndInstant() {
        Instant cutOff = Instant.parse("2026-12-31T00:00:00.5Z");
        RuleSet rules = RuleSet.of("literals", Rule.builder("tenOrMoreBeforeCutOff")
                .variable("quantityOrdered").number(new BigDecimal("10.00"))
                .operator(Operator.GREATER_THAN_OR_EQUAL_TO)
                .variable("orderedAt").date(cutOff).operator(Operator.LESS_THAN)
                .operator(Operator.AND).build());

        String json = RuleSetJson.toJson(rules);
        RuleSet back = RuleSetJson.fromJson(json);

        assertThat(json).contains("\"type\":\"number\",\"value\":\"10.00\"")
                .contains("\"type\":\"date\",\"value\":\"2026-12-31T00:00:00.500Z\"");
        assertThat(back).isEqualTo(rules);
        assertThat(back.rules()).containsExactlyElementsOf(rules.rules());
    }

    @Test
    void refusesAnUnknownTermType() {
        String json = "{\"name\":\"r\",\"rules\":[{\"name\":\"p\",\"terms\":[{\"type\":\"string\","
                + "\"value\":\"x\"}]}],\"ruleOverrides\":[]}";

        assertThatThrownBy(() -> RuleSetJson.fromJson(json))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown rule term type string");
    }

    @Test
    @DisplayName("§4.8 an override's signatures keep the app's authentications")
    void roundTripsSignaturesWithAuthentications() {
        PartySignature raisedBy = new PartySignature(new PartyIdentifier("alice"), WHEN, "asked by customer",
                new PasswordCheck("alice@acme"));
        PartySignature manager = new PartySignature(new PartyIdentifier("manager"), WHEN.plusSeconds(60), null,
                new CertificateCheck("CN=Acme CA", "04:A1"));
        RuleSet rules = RuleSet.of("r", Rule.builder("p").proposition("p").build())
                .withRuleOverride(new RuleOverride("p", true, "why", WHEN, raisedBy, List.of(manager)));

        RuleSet back = RuleSetJson.fromJson(RuleSetJson.toJson(rules));

        assertThat(back.ruleOverrides()).containsExactlyElementsOf(rules.ruleOverrides());
        assertThat(back.ruleOverrides().getFirst().raisedBy().authentication()).isEqualTo(raisedBy.authentication());
        assertThat(back.ruleOverrides().getFirst().authorizedBy()).containsExactly(manager);
    }

    @Test
    void refusesASignatureWhoseAuthenticationItCannotStore() {
        PartyAuthentication foreign = new PartyAuthentication() {};
        RuleSet rules = RuleSet.of("r", Rule.builder("p").proposition("p").build())
                .withRuleOverride(new RuleOverride("p", true, "why", WHEN,
                        new PartySignature(new PartyIdentifier("alice"), WHEN, null, foreign), List.of()));

        assertThatThrownBy(() -> RuleSetJson.toJson(rules))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("authentication");
    }
}
