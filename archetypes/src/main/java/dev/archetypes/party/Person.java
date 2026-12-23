package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * A human being (§4.11).
 *
 * <p>Equality and hash code use {@link #id()} only, so two versions of the same person are equal.
 *
 * @param id unique identifier
 * @param personName current legal name
 * @param otherPersonNames historic names and aliases
 * @param gender mandatory; {@link IsoGender#NOT_KNOWN} if not gathered
 * @param dateOfBirth nullable
 * @param description nullable
 * @param registeredIdentifiers e.g. passport or national insurance numbers
 * @param addresses addresses and their uses
 * @param preferences general preferences (§4.22), e.g. dietary
 */
public record Person(
        PartyIdentifier id,
        PersonName personName,
        List<PersonName> otherPersonNames,
        IsoGender gender,
        LocalDate dateOfBirth,
        String description,
        List<RegisteredIdentifier> registeredIdentifiers,
        List<AddressProperties> addresses,
        List<Preference> preferences)
        implements Party {

    public Person {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(personName, "personName");
        otherPersonNames = copy(otherPersonNames, "otherPersonNames");
        Objects.requireNonNull(gender, "gender");
        Preconditions.requireNullOrNonBlank(description, "description");
        registeredIdentifiers = copy(registeredIdentifiers, "registeredIdentifiers");
        addresses = copy(addresses, "addresses");
        preferences = copy(preferences, "preferences");
    }

    /** A person with no preferences. */
    public Person(
            PartyIdentifier id,
            PersonName personName,
            List<PersonName> otherPersonNames,
            IsoGender gender,
            LocalDate dateOfBirth,
            String description,
            List<RegisteredIdentifier> registeredIdentifiers,
            List<AddressProperties> addresses) {
        this(id, personName, otherPersonNames, gender, dateOfBirth, description, registeredIdentifiers, addresses,
                List.of());
    }

    /** A person with just an identifier and a name; gender {@link IsoGender#NOT_KNOWN}, everything else empty. */
    public static Person of(PartyIdentifier id, PersonName personName) {
        return new Person(id, personName, List.of(), IsoGender.NOT_KNOWN, null, null, List.of(), List.of());
    }

    /** The preferred name if there is one, else given and family name. */
    @Override
    public String name() {
        if (personName.preferredName() != null) {
            return personName.preferredName();
        }
        return personName.givenName() == null
                ? personName.familyName()
                : personName.givenName() + " " + personName.familyName();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Person that && id.equals(that.id);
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
    public Person withAddress(AddressProperties address) {
        Objects.requireNonNull(address, "address");
        return new Person(id, personName, otherPersonNames, gender, dateOfBirth, description, registeredIdentifiers,
                Stream.concat(addresses.stream(), Stream.of(address)).toList(), preferences);
    }
}
