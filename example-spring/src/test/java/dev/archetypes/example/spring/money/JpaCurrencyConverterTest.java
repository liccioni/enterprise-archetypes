package dev.archetypes.example.spring.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.ExchangeRateType;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * The stored currency converter (Phase 18a) keeps the library's rules (§11.8): one rate per pair and type at any
 * instant, rates only of types it keeps, and untyped queries that see untyped rates only. Each test works in its own
 * far-off year, so tests sharing the context's database don't overlap.
 */
@SpringBootTest
class JpaCurrencyConverterTest {

    @Autowired
    JpaCurrencyConverter converter;

    @Autowired
    CurrencyRegistry currencies;

    private static int nextYear = 3000;

    private final int year = nextYear++;

    private Currency gbp() {
        return currencies.currency("GBP");
    }

    private Currency usd() {
        return currencies.currency("USD");
    }

    private Instant day(int month, int day) {
        return Instant.parse("%d-%02d-%02dT00:00:00Z".formatted(year, month, day));
    }

    private ExchangeRate rate(String value, int fromMonth, int toMonth, String type) {
        return new ExchangeRate(gbp(), usd(), new BigDecimal(value),
                ValidityPeriod.between(day(fromMonth, 1), day(toMonth, 1)), type);
    }

    private String type() {
        String id = "t-" + UUID.randomUUID().toString().substring(0, 8);
        converter.addExchangeRateType(new ExchangeRateType(id, "a test type", ValidityPeriod.ALWAYS, List.of()));
        return id;
    }

    @Test
    void storesAndFindsARate() {
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        assertThat(converter.exchangeRateAt(gbp(), usd(), day(2, 1))).hasValueSatisfying(found -> {
            assertThat(found.rate()).isEqualByComparingTo("1.27");
            assertThat(found.validity()).isEqualTo(ValidityPeriod.between(day(1, 1), day(3, 1)));
            assertThat(found.rateType()).isNull();
        });
    }

    @Test
    void refusesAnOverlapOfTheSamePairAndType() {
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        assertThatThrownBy(() -> converter.addExchangeRate(rate("1.30", 2, 4, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("already applies");
    }

    @Test
    void allowsAnOverlapOfADifferentType() {
        String card = type();
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        converter.addExchangeRate(rate("1.24", 1, 3, card));
        assertThat(converter.exchangeRateAt(gbp(), usd(), card, day(2, 1)).orElseThrow().rate())
                .isEqualByComparingTo("1.24");
    }

    @Test
    void refusesAnUnknownType() {
        assertThatThrownBy(() -> converter.addExchangeRate(rate("1.27", 1, 3, "nobody-keeps-this")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no exchange rate type");
    }

    @Test
    void findsTheRateValidAtAnInstantAndNothingOutside() {
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        assertThat(converter.exchangeRateAt(gbp(), usd(), day(5, 1))).isEmpty();
        assertThat(converter.exchangeRateAt(usd(), gbp(), day(2, 1))).isEmpty();
    }

    @Test
    void untypedQueriesSeeOnlyUntypedRates() {
        String card = type();
        converter.addExchangeRate(rate("1.24", 1, 3, card));
        assertThat(converter.exchangeRateAt(gbp(), usd(), day(2, 1))).isEmpty();
    }

    @Test
    void ratesOverlappingAWindowComeEarliestFirst() {
        converter.addExchangeRate(rate("1.30", 5, 7, null));
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        converter.addExchangeRate(rate("1.28", 3, 5, null));
        assertThat(converter.exchangeRates(gbp(), usd(), ValidityPeriod.between(day(2, 1), day(6, 1))))
                .extracting(r -> r.rate().toPlainString()).containsExactly("1.27", "1.28", "1.3");
    }

    @Test
    void storesAndFindsTypes() {
        String id = type();
        assertThat(converter.findExchangeRateType(id)).hasValueSatisfying(found -> {
            assertThat(found.description()).isEqualTo("a test type");
            assertThat(found.validity()).isEqualTo(ValidityPeriod.ALWAYS);
        });
        assertThat(converter.exchangeRateTypes()).extracting(ExchangeRateType::identifier).contains(id);
        assertThatThrownBy(() -> converter.addExchangeRateType(
                new ExchangeRateType(id, null, ValidityPeriod.ALWAYS, List.of())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("already kept");
        assertThat(converter.findExchangeRateType("nobody-keeps-this")).isEmpty();
    }

    @Test
    void typesWithApplicabilityRulesAreNotStored() {
        RuleSet rules = RuleSet.of("tourists", RuleParser.parse("tourists", "tourist"));
        assertThatThrownBy(() -> converter.addExchangeRateType(new ExchangeRateType(
                "t-" + UUID.randomUUID(), null, ValidityPeriod.ALWAYS, List.of(rules))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("applicability rules");
    }

    @Test
    void applicableRatesAreTheValidTypedOnesAndTheUntypedOne() {
        String card = type();
        converter.addExchangeRate(rate("1.27", 1, 3, null));
        converter.addExchangeRate(rate("1.24", 1, 3, card));
        assertThat(converter.applicableExchangeRates(gbp(), usd(), day(2, 1), RuleContext.named("any")))
                .extracting(r -> r.rate().toPlainString()).contains("1.27", "1.24");
    }

    @Test
    void anOverlapOfTheSameTypeNamesTheType() {
        String card = type();
        converter.addExchangeRate(rate("1.24", 1, 3, card));
        assertThatThrownBy(() -> converter.addExchangeRate(rate("1.25", 2, 4, card)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("of type " + card);
    }

    @Test
    void anOpenEndedRateIsDescribedInPlainDates() {
        // EUR→USD: no other test uses the pair, so a rate open to the end of time overlaps none of theirs
        Currency eur = currencies.currency("EUR");
        converter.addExchangeRate(new ExchangeRate(eur, usd(), BigDecimal.ONE, ValidityPeriod.from(day(1, 1)), null));
        assertThatThrownBy(() -> converter.addExchangeRate(new ExchangeRate(eur, usd(), BigDecimal.TWO,
                ValidityPeriod.between(day(2, 1), day(4, 1)), null)))
                .hasMessageContaining("already applies from %d-01-01 until further notice".formatted(year));
    }

    @Test
    void refusesARateTheTableCantHold() {
        assertThatThrownBy(() -> converter.addExchangeRate(rate("0.0000000001", 1, 3, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at most 10 digits");
        assertThatThrownBy(() -> converter.addExchangeRate(rate("12345678901", 1, 3, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at most 10 digits");
        assertThat(converter.exchangeRateAt(gbp(), usd(), day(2, 1))).isEmpty();
    }

    @Test
    void aRateValidFromTheStartIsDescribedSo() {
        String type = type(); // a type of its own, so a rate open at the start overlaps no other test's
        converter.addExchangeRate(new ExchangeRate(gbp(), usd(), BigDecimal.ONE,
                new ValidityPeriod(null, day(3, 1)), type));
        assertThatThrownBy(() -> converter.addExchangeRate(rate("1.30", 2, 4, type)))
                .hasMessageContaining("already applies from the start to %d-03-01".formatted(year));
    }

    @Test
    void aWholeNumberRateKeepsItsDigits() {
        converter.addExchangeRate(rate("100", 1, 3, null));
        assertThat(converter.exchangeRateAt(gbp(), usd(), day(2, 1)).orElseThrow().rate().toPlainString())
                .isEqualTo("100");
    }

    @Test
    void aTypeNotValidThenAddsNoApplicableRate() {
        String old = "t-" + UUID.randomUUID().toString().substring(0, 8);
        converter.addExchangeRateType(new ExchangeRateType(old, null,
                ValidityPeriod.between(day(1, 1), day(2, 1)), List.of()));
        converter.addExchangeRate(rate("1.20", 1, 6, old));
        assertThat(converter.applicableExchangeRates(gbp(), usd(), day(4, 1), RuleContext.named("any"))).isEmpty();
    }

    @Test
    void simultaneousOverlappingRatesStoreOnlyOne() throws Exception {
        int callers = 8;
        CyclicBarrier start = new CyclicBarrier(callers);
        List<Callable<Boolean>> adds = new java.util.ArrayList<>();
        for (int i = 0; i < callers; i++) {
            String value = "1.2" + i;
            adds.add(() -> {
                start.await();
                try {
                    converter.addExchangeRate(rate(value, 1, 3, null));
                    return true;
                } catch (IllegalArgumentException overlap) {
                    return false;
                }
            });
        }
        int stored = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(callers)) {
            for (Future<Boolean> added : pool.invokeAll(adds)) {
                stored += added.get() ? 1 : 0;
            }
        }
        assertThat(stored).isEqualTo(1);
        assertThat(converter.exchangeRates(gbp(), usd(), ValidityPeriod.between(day(1, 1), day(3, 1)))).hasSize(1);
    }

    @Test
    void endsAStoredRateSoALaterOneFits() {
        String type = type(); // a type of its own: the rate is open-ended until it is ended
        UUID id = converter.store(new ExchangeRate(gbp(), usd(), BigDecimal.ONE, ValidityPeriod.from(day(1, 1)), type));
        assertThat(converter.storedExchangeRates(gbp(), usd(), type)).singleElement()
                .satisfies(stored -> assertThat(stored.id()).isEqualTo(id));
        assertThat(converter.endExchangeRate(id, day(3, 1))).hasValueSatisfying(ended ->
                assertThat(ended.rate().validity()).isEqualTo(ValidityPeriod.between(day(1, 1), day(3, 1))));
        converter.addExchangeRate(rate("1.30", 3, 5, type));
        assertThatThrownBy(() -> converter.endExchangeRate(id, day(4, 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("only be ended earlier");
        assertThatThrownBy(() -> converter.endExchangeRate(id, day(1, 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("before it starts");
        assertThat(converter.endExchangeRate(UUID.randomUUID(), day(2, 1))).isEmpty();
    }

    @Test
    void aRateOpenAtTheStartCanBeEnded() {
        String type = type();
        UUID id = converter.store(new ExchangeRate(gbp(), usd(), BigDecimal.ONE, ValidityPeriod.ALWAYS, type));
        assertThat(converter.endExchangeRate(id, day(2, 1)).orElseThrow().rate().validity())
                .isEqualTo(new ValidityPeriod(null, day(2, 1)));
    }
}
