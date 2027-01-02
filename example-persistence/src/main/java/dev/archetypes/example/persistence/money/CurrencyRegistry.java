package dev.archetypes.example.persistence.money;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.Locale;
import dev.archetypes.money.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * The currencies this app knows, by alphabetic code (Decision 2). Rows store only the code; the full
 * {@link Currency}, with its symbols and locales, is resolved here on read.
 *
 * <p>An unknown code is an error, not a guess, on read and on write alike: a currency that isn't registered can't
 * be stored, since it couldn't be read back.
 */
@Component
public class CurrencyRegistry {

    private final Map<String, Currency> currencies = new LinkedHashMap<>();

    /** Pounds sterling, euros and US dollars. */
    public CurrencyRegistry() {
        this(List.of(
                Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB"))),
                Currency.iso("EUR", "€", "c", euroArea()),
                Currency.iso("USD", "$", "¢", List.of(IsoCountryCode.of("US")))));
    }

    public CurrencyRegistry(List<Currency> currencies) {
        Objects.requireNonNull(currencies, "currencies");
        currencies.forEach(currency -> this.currencies.put(currency.alphabeticCode(), currency));
    }

    /**
     * The currency with this alphabetic code.
     *
     * @throws NoSuchElementException if no currency has the code
     */
    public Currency currency(String alphabeticCode) {
        Objects.requireNonNull(alphabeticCode, "alphabeticCode");
        Currency currency = currencies.get(alphabeticCode);
        if (currency == null) {
            throw new NoSuchElementException("no currency registered with code " + alphabeticCode);
        }
        return currency;
    }

    /** Every registered currency, in the order registered. */
    public List<Currency> all() {
        return List.copyOf(currencies.values());
    }

    /**
     * The code to store for {@code currency}.
     *
     * @throws NoSuchElementException if the currency isn't registered, so it couldn't be read back
     */
    public String codeOf(Currency currency) {
        Objects.requireNonNull(currency, "currency");
        return currency(currency.alphabeticCode()).alphabeticCode();
    }

    private static List<Locale> euroArea() {
        return List.of("AT", "BE", "DE", "ES", "FI", "FR", "IE", "IT", "NL", "PT").stream()
                .<Locale>map(IsoCountryCode::of)
                .toList();
    }
}
