package dev.archetypes.money;

import static dev.archetypes.money.MoneyTest.EUR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExchangeRateTypeTest {

    static final Currency USD = Currency.iso("USD", "$", "¢", List.of(IsoCountryCode.of("US")));
    static final Instant JAN = Instant.parse("2026-01-01T00:00:00Z");
    static final Instant FEB = Instant.parse("2026-02-01T00:00:00Z");

    static final RuleSet BANKS = RuleSet.of("banks", Rule.builder("isBank").proposition("partyIsBank").build());
    static final RuleSet LARGE = RuleSet.of("large", Rule.builder("largeAmount").variable("amount").number(10_000)
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());
    static final ExchangeRateType WHOLESALE =
            new ExchangeRateType("wholesale", "banks exchanging large amounts", ValidityPeriod.ALWAYS,
                    List.of(BANKS, LARGE));

    static RuleContext context(boolean bank, String amount) {
        return RuleContext.named("exchange").withProposition("partyIsBank", bank)
                .withVariable("amount", new BigDecimal(amount));
    }

    @Test
    @DisplayName("§11.8.1 a rate type applies when all its applicability rules hold")
    void applicability() {
        assertThat(WHOLESALE.isApplicable(context(true, "10000"))).isTrue();
        assertThat(WHOLESALE.isApplicable(context(true, "9999.99"))).isFalse();
        assertThat(WHOLESALE.isApplicable(context(false, "50000"))).isFalse();
    }

    @Test
    @DisplayName("§11.8.1 a rate type with no rules applies to everyone")
    void noRules() {
        ExchangeRateType retail = ExchangeRateType.of("retail");
        assertThat(retail.applicabilityRules()).isEmpty();
        assertThat(retail.description()).isNull();
        assertThat(retail.validity()).isEqualTo(ValidityPeriod.ALWAYS);
        assertThat(retail.isApplicable(RuleContext.named("empty"))).isTrue();
        assertThat(new ExchangeRateType("retail", null, ValidityPeriod.ALWAYS, null)).isEqualTo(retail);
    }

    @Test
    @DisplayName("§11.8.1 a rule naming a fact the context lacks is an error, not a refusal")
    void missingFact() {
        assertThatThrownBy(() -> WHOLESALE.isApplicable(RuleContext.named("empty").withProposition("partyIsBank", true)))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("amount");
    }

    @Test
    @DisplayName("§11.8.1 a rate type has a period of validity")
    void validity() {
        ExchangeRateType january = new ExchangeRateType("promo", null, ValidityPeriod.between(JAN, FEB), List.of());
        assertThat(january.isValidAt(JAN)).isTrue();
        assertThat(january.isValidAt(FEB)).isFalse();
        assertThatThrownBy(() -> january.isValidAt(null))
                .isInstanceOf(NullPointerException.class).hasMessage("at");
    }

    @Test
    @DisplayName("§11.8.1 a rate type needs an identifier and validity; a description is absent or real")
    void requiredFields() {
        assertThatThrownBy(() -> ExchangeRateType.of(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExchangeRateType("x", " ", ValidityPeriod.ALWAYS, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExchangeRateType("x", null, null, List.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("validity");
        assertThatThrownBy(() -> new ExchangeRateType("x", null, ValidityPeriod.ALWAYS, java.util.Arrays.asList(
                BANKS, null))).isInstanceOf(NullPointerException.class).hasMessage("applicabilityRules");
        assertThatThrownBy(() -> WHOLESALE.isApplicable(null))
                .isInstanceOf(NullPointerException.class).hasMessage("context");
    }

    @Test
    @DisplayName("§11.8.1 a rate may name its type; without one it is untyped, as before")
    void rateNamesItsType() {
        ExchangeRate untyped = new ExchangeRate(EUR, USD, BigDecimal.ONE, ValidityPeriod.ALWAYS);
        assertThat(untyped.rateType()).isNull();
        assertThat(untyped).isEqualTo(new ExchangeRate(EUR, USD, BigDecimal.ONE, ValidityPeriod.ALWAYS, null));
        ExchangeRate typed = new ExchangeRate(EUR, USD, BigDecimal.ONE, ValidityPeriod.ALWAYS, "wholesale");
        assertThat(typed.rateType()).isEqualTo("wholesale");
        assertThat(typed).isNotEqualTo(untyped);
        assertThatThrownBy(() -> new ExchangeRate(EUR, USD, BigDecimal.ONE, ValidityPeriod.ALWAYS, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
