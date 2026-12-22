package dev.archetypes.money;

import dev.archetypes.common.IsoCountries;
import dev.archetypes.common.IsoCountryCode;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The ISO 4217 currencies the running JDK knows (§11.5), and the countries each is accepted in (§11.6).
 *
 * <p>An extension: the book points to ISO for the data and ships none. Nothing here is typed in; the contents
 * follow the JDK version in use and, for which country uses which currency, today's date, since the JDK switches
 * a country's currency on its cutover date. The JDK has no minor-unit symbols, so this gives codes and locales
 * rather than ready-made {@link Currency} values; {@link Currency#iso(String, String, String)} combines them with
 * the caller's symbols.
 */
public final class IsoCurrencies {

    private IsoCurrencies() {}

    /** Every ISO 4217 alphabetic code the JDK knows, including historic, fund and precious-metal codes. */
    public static SortedSet<String> codes() {
        return Collections.unmodifiableSortedSet(java.util.Currency.getAvailableCurrencies().stream()
                .map(java.util.Currency::getCurrencyCode)
                .collect(Collectors.toCollection(TreeSet::new)));
    }

    /**
     * The countries whose current tender this currency is, sorted by alpha-2 code; empty for a currency no country
     * uses today (e.g. {@code DEM}, {@code XAU}) or a code the JDK doesn't know.
     */
    public static List<IsoCountryCode> countriesUsing(String alphabeticCode) {
        Objects.requireNonNull(alphabeticCode, "alphabeticCode");
        return IsoCountries.all().stream()
                .filter(country -> currencyCodeOf(country).filter(alphabeticCode::equals).isPresent())
                .toList();
    }

    /** The alphabetic code of this country's current currency, or empty if the JDK gives none (e.g. {@code AQ}). */
    public static Optional<String> currencyCodeOf(IsoCountryCode country) {
        Objects.requireNonNull(country, "country");
        java.util.Locale region = new java.util.Locale.Builder().setRegion(country.alpha2Code()).build();
        try {
            return Optional.ofNullable(java.util.Currency.getInstance(region))
                    .map(java.util.Currency::getCurrencyCode);
        } catch (IllegalArgumentException unknownCountry) {
            return Optional.empty();
        }
    }
}
