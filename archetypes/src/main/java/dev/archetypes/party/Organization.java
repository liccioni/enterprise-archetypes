package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * An administrative and functional structure, such as a company or a department (§4.16).
 *
 * <p>The book makes Organization abstract with Company and other subclasses; those are optional extras, so here it
 * is concrete and tailored by data. Equality and hash code use {@link #id()} only.
 *
 * @param id unique identifier
 * @param organizationName current name
 * @param otherOrganizationNames e.g. trading names, former names
 * @param description nullable
 * @param registeredIdentifiers e.g. company or VAT numbers
 * @param addresses addresses and their uses
 * @param preferences general preferences (§4.22)
 */
public record Organization(
        PartyIdentifier id,
        OrganizationName organizationName,
        List<OrganizationName> otherOrganizationNames,
        String description,
        List<RegisteredIdentifier> registeredIdentifiers,
        List<AddressProperties> addresses,
        List<Preference> preferences)
        implements Party {

    public Organization {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(organizationName, "organizationName");
        otherOrganizationNames = copy(otherOrganizationNames, "otherOrganizationNames");
        Preconditions.requireNullOrNonBlank(description, "description");
        registeredIdentifiers = copy(registeredIdentifiers, "registeredIdentifiers");
        addresses = copy(addresses, "addresses");
        preferences = copy(preferences, "preferences");
    }

    /** An organization with no preferences. */
    public Organization(
            PartyIdentifier id,
            OrganizationName organizationName,
            List<OrganizationName> otherOrganizationNames,
            String description,
            List<RegisteredIdentifier> registeredIdentifiers,
            List<AddressProperties> addresses) {
        this(id, organizationName, otherOrganizationNames, description, registeredIdentifiers, addresses, List.of());
    }

    /** An organization with just an identifier and a name. */
    public static Organization of(PartyIdentifier id, OrganizationName organizationName) {
        return new Organization(id, organizationName, List.of(), null, List.of(), List.of());
    }

    @Override
    public String name() {
        return organizationName.name();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Organization that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    private static <T> List<T> copy(List<T> list, String field) {
        if (list == null) {
            return List.of();
        }
        list.forEach(element -> Objects.requireNonNull(element, field));
        return List.copyOf(list);
    }

    @Override
    public Organization withAddress(AddressProperties address) {
        Objects.requireNonNull(address, "address");
        return new Organization(id, organizationName, otherOrganizationNames, description, registeredIdentifiers,
                Stream.concat(addresses.stream(), Stream.of(address)).toList(), preferences);
    }
}
