package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.util.List;
import java.util.Objects;

/**
 * A name for a person (§4.15). Only {@code familyName} is mandatory.
 *
 * <p>List components are never null: {@code null} becomes an empty list, and lists are copied.
 *
 * @param prefixes e.g. "Dr"
 * @param givenName nullable
 * @param middleNames in order
 * @param familyName mandatory
 * @param preferredName what the person likes to be called; nullable
 * @param suffixes e.g. "Jr"
 * @param uses what the name is used for, e.g. "legal"
 * @param validity when the name applies
 */
public record PersonName(
        List<String> prefixes,
        String givenName,
        List<String> middleNames,
        String familyName,
        String preferredName,
        List<String> suffixes,
        List<String> uses,
        ValidityPeriod validity) {

    public PersonName {
        prefixes = copy(prefixes, "prefixes");
        Preconditions.requireNullOrNonBlank(givenName, "givenName");
        middleNames = copy(middleNames, "middleNames");
        Preconditions.requireNonBlank(familyName, "familyName");
        Preconditions.requireNullOrNonBlank(preferredName, "preferredName");
        suffixes = copy(suffixes, "suffixes");
        uses = copy(uses, "uses");
        Objects.requireNonNull(validity, "validity");
    }

    /** A name with just a given and family name, valid always. {@code givenName} may be null. */
    public static PersonName of(String givenName, String familyName) {
        return new PersonName(List.of(), givenName, List.of(), familyName, null, List.of(), List.of(),
                ValidityPeriod.ALWAYS);
    }

    private static List<String> copy(List<String> list, String field) {
        if (list == null) {
            return List.of();
        }
        list.forEach(element -> Preconditions.requireNonBlank(element, field));
        return List.copyOf(list);
    }
}
