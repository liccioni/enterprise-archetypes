package dev.archetypes.common;

import java.util.Arrays;
import java.util.Objects;

/**
 * A country as identified by ISO 3166 (§11.6).
 *
 * <p>The book's inherited {@code identifier} and {@code name} are the alpha-2 code and the short name.
 *
 * @param alpha2Code two upper-case letters, e.g. {@code DE}
 * @param shortName the country's short name, e.g. {@code Germany}
 * @param alpha3Code nullable; three upper-case letters, e.g. {@code DEU}
 * @param numericCode nullable; three digits kept as a string, since it may have leading zeros, e.g. {@code 008}
 * @param officialName nullable, e.g. {@code Federal Republic of Germany}
 * @param description nullable; not part of ISO 3166
 */
public record IsoCountryCode(
        String alpha2Code, String shortName, String alpha3Code, String numericCode, String officialName,
        String description)
        implements Locale {

    public IsoCountryCode {
        Objects.requireNonNull(alpha2Code, "alpha2Code");
        requireMatches(alpha2Code, "[A-Z]{2}", "alpha2Code");
        Preconditions.requireNonBlank(shortName, "shortName");
        if (alpha3Code != null) {
            requireMatches(alpha3Code, "[A-Z]{3}", "alpha3Code");
        }
        if (numericCode != null) {
            requireMatches(numericCode, "[0-9]{3}", "numericCode");
        }
        Preconditions.requireNullOrNonBlank(officialName, "officialName");
        Preconditions.requireNullOrNonBlank(description, "description");
    }

    /** A country with only its alpha-2 code and short name. */
    public IsoCountryCode(String alpha2Code, String shortName) {
        this(alpha2Code, shortName, null, null, null, null);
    }

    /**
     * The country with this alpha-2 code, with its English short name and alpha-3 code taken from the JDK.
     *
     * @throws IllegalArgumentException if the JDK doesn't know the code
     */
    public static IsoCountryCode of(String alpha2Code) {
        Objects.requireNonNull(alpha2Code, "alpha2Code");
        if (Arrays.stream(java.util.Locale.getISOCountries()).noneMatch(alpha2Code::equals)) {
            throw new IllegalArgumentException("not an ISO 3166 alpha-2 code: " + alpha2Code);
        }
        java.util.Locale jdk = new java.util.Locale.Builder().setRegion(alpha2Code).build();
        return new IsoCountryCode(alpha2Code, jdk.getDisplayCountry(java.util.Locale.ENGLISH), jdk.getISO3Country(),
                null, null, null);
    }

    @Override
    public String identifier() {
        return alpha2Code;
    }

    @Override
    public String name() {
        return shortName;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof IsoCountryCode other && alpha2Code.equals(other.alpha2Code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(IsoCountryCode.class, alpha2Code);
    }

    private static void requireMatches(String value, String pattern, String field) {
        if (!value.matches(pattern)) {
            throw new IllegalArgumentException(field + " must match " + pattern + ": " + value);
        }
    }
}
