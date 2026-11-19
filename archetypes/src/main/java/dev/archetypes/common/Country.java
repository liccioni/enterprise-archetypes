package dev.archetypes.common;

import java.util.Objects;

/**
 * A country, identified by its ISO 3166-1 alpha-2 code.
 *
 * <p>A stand-in for the book's ISOCountryCode (ch 11) until the Money archetype lands.
 *
 * @param alpha2Code two upper-case letters, e.g. {@code GB}
 * @param name the country's name
 */
public record Country(String alpha2Code, String name) {

    public Country {
        Objects.requireNonNull(alpha2Code, "alpha2Code");
        if (!alpha2Code.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("alpha2Code must be two upper-case letters: " + alpha2Code);
        }
        Preconditions.requireNonBlank(name, "name");
    }
}
