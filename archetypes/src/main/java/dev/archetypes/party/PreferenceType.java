package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.UniqueIdentifier;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A range of options a party may choose between, such as the meals offered on a flight (§4.22, Figure 4.15).
 *
 * @param name what is being chosen
 * @param description nullable
 * @param options one or more, with distinct names, in the order given
 * @param thing the product or service the choice concerns; nullable
 */
public record PreferenceType(String name, String description, List<PreferenceOption> options, UniqueIdentifier thing) {

    public PreferenceType {
        Preconditions.requireNonBlank(name, "name");
        Preconditions.requireNullOrNonBlank(description, "description");
        Objects.requireNonNull(options, "options");
        options.forEach(option -> Objects.requireNonNull(option, "options"));
        options = List.copyOf(options);
        if (options.isEmpty()) {
            throw new IllegalArgumentException("§4.22 preference type " + name + " needs at least one option");
        }
        Set<String> names = new HashSet<>();
        for (PreferenceOption option : options) {
            if (!names.add(option.name())) {
                throw new IllegalArgumentException(
                        "§4.22 preference type " + name + " offers two options named " + option.name());
            }
        }
    }

    /** The option called {@code name}, if this type offers one. */
    public Optional<PreferenceOption> option(String name) {
        return options.stream().filter(option -> option.name().equals(name)).findFirst();
    }
}
