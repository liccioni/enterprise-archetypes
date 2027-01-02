package dev.archetypes.example.spring;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.ExchangeRateType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds exchange rates for the demo (Phase 18a, §11.8): a {@code card} rate type, untyped GBP→EUR and GBP→USD rates
 * for the 30 days either side of start-up and lower ones before that (back to the start of 2026, so the demo's dated
 * orders convert too), and a card GBP→USD rate for now.
 *
 * <p>Runs after {@link OrderEventsRunner}, under {@link WidgetSaleRunner}'s property, in one transaction.
 */
@Component
@org.springframework.core.annotation.Order(7)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class ExchangeRatesRunner implements CommandLineRunner {

    static final String CARD = "card";

    private static final Instant EARLIEST = Instant.parse("2026-01-01T00:00:00Z");

    private final CurrencyConverter converter;
    private final CurrencyRegistry currencies;

    ExchangeRatesRunner(CurrencyConverter converter, CurrencyRegistry currencies) {
        this.converter = converter;
        this.currencies = currencies;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Instant today = Instant.now().truncatedTo(ChronoUnit.DAYS);
        ValidityPeriod current = ValidityPeriod.between(today.minus(Duration.ofDays(30)),
                today.plus(Duration.ofDays(30)));
        ValidityPeriod previous = ValidityPeriod.between(EARLIEST, current.validFrom());
        converter.addExchangeRateType(new ExchangeRateType(CARD, "Rates a card network applies", ValidityPeriod.ALWAYS,
                List.of()));
        rate("EUR", "1.16", previous, null);
        rate("USD", "1.25", previous, null);
        rate("EUR", "1.17", current, null);
        rate("USD", "1.27", current, null);
        rate("USD", "1.24", current, CARD);
    }

    private void rate(String to, String rate, ValidityPeriod validity, String type) {
        Currency gbp = currencies.currency("GBP");
        converter.addExchangeRate(new ExchangeRate(gbp, currencies.currency(to), new BigDecimal(rate), validity, type));
    }
}
