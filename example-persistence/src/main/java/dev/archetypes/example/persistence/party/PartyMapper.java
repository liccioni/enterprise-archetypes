package dev.archetypes.example.persistence.party;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.party.AddressEmbeddable.Kind;
import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.Preference;
import dev.archetypes.party.RegisteredIdentifier;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** Maps a {@link Party} to its {@link PartyEntity} and back. Pure functions; no Spring. */
public final class PartyMapper {

    private PartyMapper() {}

    /**
     * A new entity holding every field of {@code party}; its {@code seq} is left for the manager to set.
     *
     * @throws IllegalArgumentException if a preference concerns a thing named by an identifier type other than the
     *     library's own, which {@link PreferenceJson} can't read back
     */
    public static PartyEntity toEntity(Party party) {
        Objects.requireNonNull(party, "party");
        PartyEntity entity = new PartyEntity(party.id().identifier(), party.kind());
        entity.description = party.description();
        entity.preferences = PreferenceJson.toJson(party.preferences(), party.id().identifier());
        switch (party) {
            case Person person -> {
                entity.gender = person.gender();
                entity.dateOfBirth = person.dateOfBirth();
                entity.personNames.add(toEmbeddable(person.personName()));
                person.otherPersonNames().forEach(name -> entity.personNames.add(toEmbeddable(name)));
            }
            case Organization organization -> {
                entity.organizationNames.add(toEmbeddable(organization.organizationName()));
                organization.otherOrganizationNames()
                        .forEach(name -> entity.organizationNames.add(toEmbeddable(name)));
            }
        }
        party.registeredIdentifiers().forEach(id -> entity.registeredIdentifiers.add(new RegisteredIdentifierEmbeddable(
                id.identifier(), id.type(), id.registrationAuthority(), id.validity().validFrom(),
                id.validity().validTo())));
        party.addresses().forEach(address -> entity.addresses.add(toEmbeddable(address)));
        entity.knownNames = knownNames(party);
        return entity;
    }

    /** The party {@code entity} holds. */
    public static Party toParty(PartyEntity entity) {
        Objects.requireNonNull(entity, "entity");
        PartyIdentifier id = new PartyIdentifier(entity.id);
        List<RegisteredIdentifier> registeredIdentifiers = entity.registeredIdentifiers.stream()
                .map(r -> new RegisteredIdentifier(r.identifier, r.type, r.registrationAuthority,
                        validity(r.validFrom, r.validTo)))
                .toList();
        List<AddressProperties> addresses = entity.addresses.stream().map(PartyMapper::toAddressProperties).toList();
        List<Preference> preferences = PreferenceJson.fromJson(entity.preferences);
        return switch (entity.kind) {
            case PERSON -> {
                List<PersonName> names = entity.personNames.stream().map(PartyMapper::toPersonName).toList();
                yield new Person(id, names.getFirst(), names.subList(1, names.size()), entity.gender,
                        entity.dateOfBirth, entity.description, registeredIdentifiers, addresses, preferences);
            }
            case ORGANIZATION -> {
                List<OrganizationName> names =
                        entity.organizationNames.stream().map(PartyMapper::toOrganizationName).toList();
                yield new Organization(id, names.getFirst(), names.subList(1, names.size()), entity.description,
                        registeredIdentifiers, addresses, preferences);
            }
        };
    }

    /**
     * The names {@link dev.archetypes.party.PartyManager#findPartiesByName} matches, lower-cased: the display name,
     * a person's given and family name and preferred name for each of their names, an organization's every name.
     * The same rule as {@code InMemoryPartyManager}.
     */
    static Set<String> knownNames(Party party) {
        Stream<String> legalAndOther = switch (party) {
            case Person p -> Stream.concat(Stream.of(p.personName()), p.otherPersonNames().stream())
                    .flatMap(n -> Stream.of(fullName(n), n.preferredName()));
            case Organization o -> Stream.concat(Stream.of(o.organizationName()), o.otherOrganizationNames().stream())
                    .map(OrganizationName::name);
        };
        Set<String> names = new HashSet<>();
        Stream.concat(Stream.of(party.name()), legalAndOther)
                .filter(Objects::nonNull)
                .forEach(name -> names.add(lowerCase(name)));
        return names;
    }

    static String lowerCase(String name) {
        return name.toLowerCase(java.util.Locale.ROOT);
    }

    private static String fullName(PersonName name) {
        return name.givenName() == null ? name.familyName() : name.givenName() + " " + name.familyName();
    }

    private static PersonNameEmbeddable toEmbeddable(PersonName name) {
        return new PersonNameEmbeddable(name.prefixes(), name.givenName(), name.middleNames(), name.familyName(),
                name.preferredName(), name.suffixes(), name.uses(), name.validity().validFrom(),
                name.validity().validTo());
    }

    private static PersonName toPersonName(PersonNameEmbeddable name) {
        return new PersonName(name.prefixes, name.givenName, name.middleNames, name.familyName, name.preferredName,
                name.suffixes, name.uses, validity(name.validFrom, name.validTo));
    }

    private static OrganizationNameEmbeddable toEmbeddable(OrganizationName name) {
        return new OrganizationNameEmbeddable(name.name(), name.use(), name.validity().validFrom(),
                name.validity().validTo());
    }

    private static OrganizationName toOrganizationName(OrganizationNameEmbeddable name) {
        return new OrganizationName(name.name, name.use, validity(name.validFrom, name.validTo));
    }

    static AddressEmbeddable toEmbeddable(AddressProperties properties) {
        Address address = properties.address();
        Kind kind = switch (address) {
            case GeographicAddress a -> Kind.GEOGRAPHIC;
            case TelecomAddress a -> Kind.TELECOM;
            case EmailAddress a -> Kind.EMAIL;
            case WebPageAddress a -> Kind.WEB_PAGE;
        };
        AddressEmbeddable row = new AddressEmbeddable(kind, properties.uses().stream().sorted().toList(),
                address.validity().validFrom(), address.validity().validTo());
        switch (address) {
            case GeographicAddress a -> {
                row.addressLines = a.addressLines();
                row.city = a.city();
                row.regionOrState = a.regionOrState();
                row.zipOrPostCode = a.zipOrPostCode();
                IsoCountryCode country = a.country();
                row.countryAlpha2Code = country.alpha2Code();
                row.countryShortName = country.shortName();
                row.countryAlpha3Code = country.alpha3Code();
                row.countryNumericCode = country.numericCode();
                row.countryOfficialName = country.officialName();
                row.countryDescription = country.description();
            }
            case TelecomAddress a -> {
                row.countryCode = a.countryCode();
                row.nationalDirectDialingPrefix = a.nationalDirectDialingPrefix();
                row.areaCode = a.areaCode();
                row.number = a.number();
                row.extension = a.extension();
                row.physicalType = a.physicalType();
            }
            case EmailAddress a -> row.emailAddress = a.emailAddress();
            case WebPageAddress a -> row.url = a.url();
        }
        return row;
    }

    private static AddressProperties toAddressProperties(AddressEmbeddable row) {
        ValidityPeriod validity = validity(row.validFrom, row.validTo);
        Address address = switch (row.kind) {
            case GEOGRAPHIC -> new GeographicAddress(row.addressLines, row.city, row.regionOrState,
                    row.zipOrPostCode, new IsoCountryCode(row.countryAlpha2Code, row.countryShortName,
                            row.countryAlpha3Code, row.countryNumericCode, row.countryOfficialName,
                            row.countryDescription),
                    validity);
            case TELECOM -> new TelecomAddress(row.countryCode, row.nationalDirectDialingPrefix, row.areaCode,
                    row.number, row.extension, row.physicalType, validity);
            case EMAIL -> new EmailAddress(row.emailAddress, validity);
            case WEB_PAGE -> new WebPageAddress(row.url, validity);
        };
        return new AddressProperties(address, Set.copyOf(row.uses));
    }

    private static ValidityPeriod validity(java.time.Instant from, java.time.Instant to) {
        return new ValidityPeriod(from, to);
    }
}
