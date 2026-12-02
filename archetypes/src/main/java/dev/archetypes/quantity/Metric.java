package dev.archetypes.quantity;

/**
 * A standard of measurement (§10.5), such as a unit or a currency.
 *
 * <p>Not sealed, unlike most families here: {@code dev.archetypes.money.Currency} is a Metric in another package.
 */
public interface Metric {

    /** The metric's name, e.g. {@code meter}. */
    String name();

    /** The standard symbol, e.g. {@code m}, or {@code null} if it has none. */
    String symbol();

    /** A formal definition, or {@code null}. */
    String definition();
}
