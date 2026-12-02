package dev.archetypes.common;

import java.util.Objects;

/**
 * Any locale that isn't a country, e.g. a loyalty programme in which air miles have value (§11.6).
 *
 * @param identifier unique identifier of the locale
 * @param name the locale's name
 * @param description nullable
 */
public record GeneralLocale(String identifier, String name, String description) implements Locale {

    public GeneralLocale {
        Preconditions.requireNonBlank(identifier, "identifier");
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GeneralLocale other && identifier.equals(other.identifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(GeneralLocale.class, identifier);
    }
}
