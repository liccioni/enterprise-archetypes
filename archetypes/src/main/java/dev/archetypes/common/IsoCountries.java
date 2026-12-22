package dev.archetypes.common;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The ISO 3166 countries the running JDK knows (§11.6), as {@link IsoCountryCode}s built by
 * {@link IsoCountryCode#of(String)}: English short name and alpha-3 code, with no numeric code or official name,
 * since the JDK has neither.
 *
 * <p>An extension: the book points to ISO for the data and ships none. Nothing here is typed in; the contents
 * follow the JDK version in use. Unknown codes give an empty result; {@code IsoCountryCode.of} is the lookup that
 * throws.
 */
public final class IsoCountries {

    private IsoCountries() {}

    /** Every country the JDK knows, sorted by alpha-2 code. */
    public static List<IsoCountryCode> all() {
        return java.util.Locale.getISOCountries(java.util.Locale.IsoCountryCode.PART1_ALPHA2).stream()
                .sorted()
                .map(IsoCountryCode::of)
                .toList();
    }

    /** The country with this alpha-2 code, e.g. {@code DE}, or empty if the JDK doesn't know it. */
    public static Optional<IsoCountryCode> byAlpha2(String alpha2Code) {
        Objects.requireNonNull(alpha2Code, "alpha2Code");
        if (!java.util.Locale.getISOCountries(java.util.Locale.IsoCountryCode.PART1_ALPHA2).contains(alpha2Code)) {
            return Optional.empty();
        }
        return Optional.of(IsoCountryCode.of(alpha2Code));
    }

    /** The country with this alpha-3 code, e.g. {@code DEU}, or empty if the JDK doesn't know it. */
    public static Optional<IsoCountryCode> byAlpha3(String alpha3Code) {
        Objects.requireNonNull(alpha3Code, "alpha3Code");
        return all().stream().filter(country -> alpha3Code.equals(country.alpha3Code())).findFirst();
    }
}
