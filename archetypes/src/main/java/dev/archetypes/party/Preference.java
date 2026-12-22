package dev.archetypes.party;

import dev.archetypes.quantity.Quantity;
import java.util.Objects;

/**
 * A party's expressed choice of, or liking for, one of the options its type offers (§4.22, Figure 4.16).
 *
 * <p>A party holds its general preferences; preferences that arise in a role, such as a customer's, are held with
 * the role ({@code Customer.preferences()} in the CRM archetype).
 *
 * @param type the range the choice is made from
 * @param option the chosen option, one of {@code type}'s
 * @param preferenceWeight how much the preference matters to its owner, e.g. a score in {@code Units.ONE}; nullable
 */
public record Preference(PreferenceType type, PreferenceOption option, Quantity preferenceWeight) {

    public Preference {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(option, "option");
        if (!type.options().contains(option)) {
            throw new IllegalArgumentException("§4.22 " + option.name() + " is not an option of preference type "
                    + type.name());
        }
    }

    /** An unweighted preference. */
    public Preference(PreferenceType type, PreferenceOption option) {
        this(type, option, null);
    }

    public String optionName() {
        return option.name();
    }

    /** Nullable. */
    public String optionDescription() {
        return option.description();
    }
}
