package dev.archetypes.money;

import dev.archetypes.common.Locale;
import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.quantity.Metric;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * A standard of value for measuring money (§11.5, Table 11.2), accepted in one or more locales.
 *
 * <p>The book's ISOCurrency and NonISOCurrency subclasses become the {@code iso} flag, and its introduction and
 * expiration dates one {@link ValidityPeriod}. A currency is identified by its alphabetic code: two currencies are
 * {@code equals} when their codes are.
 *
 * @param alphabeticCode e.g. {@code EUR}; three upper-case letters for an ISO currency
 * @param name e.g. {@code Pound Sterling}
 * @param definition nullable, e.g. {@code The monetary unit of the U.K.}
 * @param numericCode nullable; three digits for an ISO currency, e.g. {@code 826}
 * @param majorUnitSymbol e.g. {@code £}; also the currency's {@link #symbol()}
 * @param minorUnitSymbol nullable if the currency has no minor unit, e.g. {@code p}
 * @param ratioOfMinorUnitToMajorUnit positive, e.g. 100 cents to the dollar; 1 if there is no minor unit
 * @param validity from introduction to expiration; {@link ValidityPeriod#ALWAYS} if neither is known
 * @param iso whether ISO 4217 defines the currency
 * @param locales where the currency is accepted; at least one
 */
public record Currency(
        String alphabeticCode,
        String name,
        String definition,
        String numericCode,
        String majorUnitSymbol,
        String minorUnitSymbol,
        BigDecimal ratioOfMinorUnitToMajorUnit,
        ValidityPeriod validity,
        boolean iso,
        List<Locale> locales)
        implements Metric {

    public Currency {
        Preconditions.requireNonBlank(alphabeticCode, "alphabeticCode");
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(definition, "definition");
        Preconditions.requireNullOrNonBlank(numericCode, "numericCode");
        Preconditions.requireNonBlank(majorUnitSymbol, "majorUnitSymbol");
        Preconditions.requireNullOrNonBlank(minorUnitSymbol, "minorUnitSymbol");
        Objects.requireNonNull(ratioOfMinorUnitToMajorUnit, "ratioOfMinorUnitToMajorUnit");
        Objects.requireNonNull(validity, "validity");
        Objects.requireNonNull(locales, "locales");
        locales = List.copyOf(locales);
        if (ratioOfMinorUnitToMajorUnit.signum() <= 0) {
            throw new IllegalArgumentException("ratioOfMinorUnitToMajorUnit must be positive");
        }
        if (minorUnitSymbol == null && ratioOfMinorUnitToMajorUnit.compareTo(BigDecimal.ONE) != 0) {
            throw new IllegalArgumentException("a currency without a minor unit has ratioOfMinorUnitToMajorUnit 1");
        }
        if (locales.isEmpty()) {
            throw new IllegalArgumentException("a currency is accepted in at least one locale");
        }
        if (iso && !alphabeticCode.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("an ISO 4217 alphabetic code is three upper-case letters: " + alphabeticCode);
        }
        if (iso && numericCode != null && !numericCode.matches("[0-9]{3}")) {
            throw new IllegalArgumentException("an ISO 4217 numeric code is three digits: " + numericCode);
        }
    }

    /**
     * The ISO 4217 currency with this code, with its English name, numeric code and minor-unit ratio taken from the
     * JDK.
     *
     * @param minorUnitSymbol nullable if the currency has no minor unit
     * @throws IllegalArgumentException if the JDK doesn't know the code
     */
    public static Currency iso(String alphabeticCode, String majorUnitSymbol, String minorUnitSymbol,
            List<Locale> locales) {
        java.util.Currency jdk = java.util.Currency.getInstance(Objects.requireNonNull(alphabeticCode, "alphabeticCode"));
        int digits = jdk.getDefaultFractionDigits();
        BigDecimal ratio = digits <= 0 ? BigDecimal.ONE : BigDecimal.TEN.pow(digits);
        return new Currency(alphabeticCode, jdk.getDisplayName(java.util.Locale.ENGLISH), null,
                jdk.getNumericCodeAsString(), majorUnitSymbol, minorUnitSymbol, ratio, ValidityPeriod.ALWAYS, true,
                locales);
    }

    /**
     * The ISO 4217 currency with this code, accepted in the countries whose current tender it is
     * ({@link IsoCurrencies#countriesUsing(String)}).
     *
     * @param minorUnitSymbol nullable if the currency has no minor unit
     * @throws IllegalArgumentException if the JDK doesn't know the code or no country uses it; for such a currency
     *     pass its locales to {@link #iso(String, String, String, List)}
     */
    public static Currency iso(String alphabeticCode, String majorUnitSymbol, String minorUnitSymbol) {
        Objects.requireNonNull(alphabeticCode, "alphabeticCode");
        if (!IsoCurrencies.codes().contains(alphabeticCode)) {
            throw new IllegalArgumentException("unknown ISO 4217 code: " + alphabeticCode);
        }
        List<Locale> locales = List.copyOf(IsoCurrencies.countriesUsing(alphabeticCode));
        if (locales.isEmpty()) {
            throw new IllegalArgumentException("no country uses " + alphabeticCode
                    + " as its current tender; give its locales to iso(code, majorUnitSymbol, minorUnitSymbol, locales)");
        }
        return iso(alphabeticCode, majorUnitSymbol, minorUnitSymbol, locales);
    }

    /** A currency outside ISO 4217, such as air miles, with no minor unit. */
    public static Currency nonIso(String alphabeticCode, String name, String majorUnitSymbol, List<Locale> locales) {
        return new Currency(alphabeticCode, name, null, null, majorUnitSymbol, null, BigDecimal.ONE,
                ValidityPeriod.ALWAYS, false, locales);
    }

    /** The major unit symbol (§11.5). */
    @Override
    public String symbol() {
        return majorUnitSymbol;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Currency other && alphabeticCode.equals(other.alphabeticCode);
    }

    @Override
    public int hashCode() {
        return alphabeticCode.hashCode();
    }
}
