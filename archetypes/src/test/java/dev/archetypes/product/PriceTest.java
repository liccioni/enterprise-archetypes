package dev.archetypes.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.money.Currency;
import dev.archetypes.money.Money;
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
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PriceTest {

    static final Currency GBP = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));
    static final Currency EUR = Currency.iso("EUR", "€", "c", List.of(IsoCountryCode.of("FR")));
    static final Instant NOW = Instant.parse("2026-07-01T12:00:00Z");
    static final PartySignature MANAGER = new PartySignature(new PartyIdentifier("manager"), NOW, null, null);

    static final RuleSet VOLUME = RuleSet.of("volume", Rule.builder("tenOrMore")
            .variable("quantityOrdered").variable("volumeThreshold")
            .operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());

    static Money gbp(String amount) {
        return new Money(new BigDecimal(amount), GBP);
    }

    static RuleContext ordering(int quantity) {
        return RuleContext.named("order")
                .withVariable("quantityOrdered", BigDecimal.valueOf(quantity))
                .withVariable("volumeThreshold", BigDecimal.TEN);
    }

    @Test
    @DisplayName("§7.22 a price with no preconditions is available to anyone")
    void noPreconditions() {
        Price list = new Price(gbp("2.50"));
        assertThat(list.validity()).isEqualTo(ValidityPeriod.ALWAYS);
        assertThat(list.preconditions()).isNull();
        assertThat(list.isValid(RuleContext.named("anyone"), NOW)).isTrue();
    }

    @Test
    @DisplayName("§7.22 a price is available only if its preconditions hold")
    void preconditionsMustHold() {
        Price volume = new Price(gbp("2.25"), ValidityPeriod.ALWAYS, VOLUME);
        assertThat(volume.isValid(ordering(12), NOW)).isTrue();
        assertThat(volume.isValid(ordering(10), NOW)).isTrue();
        assertThat(volume.isValid(ordering(9), NOW)).isFalse();
    }

    @Test
    @DisplayName("§7.22 a price is available only within its validity")
    void validityMustHold() {
        Instant june = Instant.parse("2026-06-01T00:00:00Z");
        Instant september = Instant.parse("2026-09-01T00:00:00Z");
        Price summer = new Price(gbp("2.00"), ValidityPeriod.between(june, september), null);
        RuleContext anyone = RuleContext.named("anyone");
        assertThat(summer.isValid(anyone, june)).isTrue();
        assertThat(summer.isValid(anyone, september.minusNanos(1))).isTrue();
        assertThat(summer.isValid(anyone, september)).isFalse();
        assertThat(summer.isValid(anyone, june.minusNanos(1))).isFalse();

        Price fromJune = new Price(gbp("2.00"), ValidityPeriod.from(june), null);
        assertThat(fromJune.isValid(anyone, june.minusNanos(1))).isFalse();
        assertThat(fromJune.isValid(anyone, Instant.parse("2099-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    @DisplayName("§7.22.2 an override lets a price through")
    void overrideLetsPriceThrough() {
        Price volume = new Price(gbp("2.25"), ValidityPeriod.ALWAYS, VOLUME);
        RuleContext ceoUpgrade = ordering(3).withRuleOverride(
                new RuleOverride("tenOrMore", true, "valued customer", NOW, MANAGER, List.of()));
        assertThat(volume.isValid(ordering(3), NOW)).isFalse();
        assertThat(volume.isValid(ceoUpgrade, NOW)).isTrue();
    }

    @Test
    @DisplayName("§7.22 a missing fact is an error")
    void missingFactIsAnError() {
        Price volume = new Price(gbp("2.25"), ValidityPeriod.ALWAYS, VOLUME);
        RuleContext noQuantity = RuleContext.named("order").withVariable("volumeThreshold", BigDecimal.TEN);
        assertThatThrownBy(() -> volume.isValid(noQuantity, NOW))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("quantityOrdered");
    }

    @Test
    @DisplayName("§7.22 a missing fact is an error whatever the date")
    void missingFactOutsideValidity() {
        Price expired = new Price(gbp("2.25"), ValidityPeriod.between(NOW.minusSeconds(60), NOW), VOLUME);
        assertThatThrownBy(() -> expired.isValid(RuleContext.named("empty"), NOW))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("quantityOrdered");
        assertThat(expired.isValid(ordering(12), NOW)).isFalse();
    }

    @Test
    @DisplayName("§7.22.1 an arbitrary price stands alone")
    void arbitraryPrice() {
        ArbitraryPrice shopSoiled = new ArbitraryPrice(gbp("300"), "shop-soiled", List.of(MANAGER));
        SalePrice sale = shopSoiled;
        assertThat(sale.amount()).isEqualTo(gbp("300.00"));
        assertThat(shopSoiled.approvedBy()).containsExactly(MANAGER);
        assertThat(new ArbitraryPrice(gbp("300"), null, null).approvedBy()).isEmpty();
        assertThatThrownBy(() -> new ArbitraryPrice(gbp("300"), " ", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ArbitraryPrice(null, "why", List.of())).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.22 a price needs an amount and a validity")
    void nullsRefused() {
        assertThatThrownBy(() -> new Price(null)).isInstanceOf(NullPointerException.class).hasMessage("amount");
        assertThatThrownBy(() -> new Price(gbp("1"), null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("validity");
        assertThatThrownBy(() -> new Price(gbp("1")).isValid(null, NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Price(gbp("1")).isValid(RuleContext.named("x"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§7.22 prices in other currencies are other prices")
    void currencyMatters() {
        assertThat(new Price(gbp("1"))).isNotEqualTo(new Price(new Money(BigDecimal.ONE, EUR)));
        assertThat(new Price(gbp("1.00"))).isEqualTo(new Price(gbp("1")));
    }
}
