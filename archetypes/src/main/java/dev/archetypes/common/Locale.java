package dev.archetypes.common;

/**
 * A place, location or context in which something, such as a currency, has meaning (§11.6).
 *
 * <p>The book's Locale is open to subclasses; here it is sealed over {@link IsoCountryCode} and
 * {@link GeneralLocale}, and other kinds of locale (e.g. a loyalty programme) are {@code GeneralLocale}s held as
 * data. It lives in {@code common} rather than {@code money} because party addresses use it too.
 * Locales are equal when their identifiers are.
 */
public sealed interface Locale permits IsoCountryCode, GeneralLocale {

    /** Unique identifier of the locale. */
    String identifier();

    String name();

    /** A brief description, or {@code null}. */
    String description();
}
