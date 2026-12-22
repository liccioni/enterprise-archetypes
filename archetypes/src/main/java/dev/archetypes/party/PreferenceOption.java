package dev.archetypes.party;

import dev.archetypes.common.Preconditions;

/**
 * One of the options a {@link PreferenceType} offers (§4.22).
 *
 * @param name what the option is called, unique within its type
 * @param description nullable
 */
public record PreferenceOption(String name, String description) {

    public PreferenceOption {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
    }
}
