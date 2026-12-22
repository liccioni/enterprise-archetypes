package dev.archetypes.example.spring.web;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.party.Things;
import dev.archetypes.party.Address;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.Party;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.party.RegisteredIdentifier;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A party to add (§4.4): a {@code PERSON} with a family name, or an {@code ORGANIZATION} with a name, and whatever
 * else the archetype holds. Only {@code kind} and the name are required; the server picks the identifier unless
 * {@code id} gives one, which §4.6 then checks is new.
 *
 * <p>A person's name is given in parts at the top level ({@code prefixes} to {@code nameUses}); an organization's as
 * {@code name} and {@code nameUse}. {@code otherNames} take the same fields for the party's kind, with a validity.
 */
record NewParty(
        String id,
        String kind,
        String name,
        String nameUse,
        List<String> prefixes,
        String givenName,
        List<String> middleNames,
        String familyName,
        String preferredName,
        List<String> suffixes,
        List<String> nameUses,
        List<OtherName> otherNames,
        IsoGender gender,
        LocalDate dateOfBirth,
        String description,
        List<NewRegisteredIdentifier> registeredIdentifiers,
        List<NewAddress> addresses,
        List<NewPreference> preferences) {

    /** V1's column sizes: {@code party_organization_name.name}, {@code party_person_name.*}, {@code party.description}. */
    static final int MAX_NAME = 500;
    static final int MAX_PERSON_NAME_PART = 200;
    static final int MAX_DESCRIPTION = 2000;

    /** The units a preference may be weighed in, by name: the book's catalogue ({@link Units}). */
    private static final Map<String, BaseUnit> UNITS = Stream.of(Units.METER, Units.KILOGRAM, Units.SECOND,
                    Units.AMPERE, Units.KELVIN, Units.MOLE, Units.CANDELA, Units.MAN_HOUR, Units.ONE)
            .collect(java.util.stream.Collectors.toUnmodifiableMap(BaseUnit::name, Function.identity()));

    /** Another name the party has had or goes by; the fields that apply to its kind. */
    record OtherName(
            String name, String nameUse, List<String> prefixes, String givenName, List<String> middleNames,
            String familyName, String preferredName, List<String> suffixes, List<String> nameUses,
            Instant validFrom, Instant validTo) {}

    record NewRegisteredIdentifier(
            String identifier, String type, String registrationAuthority, Instant validFrom, Instant validTo) {}

    /**
     * An address of one {@code kind}: {@code GEOGRAPHIC} (lines, city, regionOrState, zipOrPostCode and an ISO 3166
     * alpha-2 country), {@code TELECOM} (the number in parts), {@code EMAIL} or {@code WEB_PAGE}; with what it is
     * used for.
     */
    record NewAddress(
            String kind, List<String> lines, String city, String regionOrState, String zipOrPostCode, String country,
            String countryCode, String nationalDirectDialingPrefix, String areaCode, String number, String extension,
            String physicalType, String emailAddress, String url, List<String> uses, Instant validFrom,
            Instant validTo) {}

    /** A choice among a type's options (§4.22), optionally weighed in one of the book's units. */
    record NewPreference(NewPreferenceType type, String option, NewQuantity weight) {}

    record NewPreferenceType(String name, String description, List<NewOption> options, NewThing thing) {}

    record NewOption(String name, String description) {}

    /** The thing a preference concerns, as one of the library's identifier kinds, e.g. {@code ProductIdentifier}. */
    record NewThing(String kind, String identifier) {}

    record NewQuantity(BigDecimal amount, String unit) {}

    Party toParty() {
        atMost(name, MAX_NAME, "name");
        atMost(givenName, MAX_PERSON_NAME_PART, "givenName");
        atMost(familyName, MAX_PERSON_NAME_PART, "familyName");
        atMost(description, MAX_DESCRIPTION, "description");
        if (kind == null) {
            throw new IllegalArgumentException("kind must be PERSON or ORGANIZATION");
        }
        PartyIdentifier partyId = id == null ? PartyIdentifier.random() : new PartyIdentifier(id);
        List<RegisteredIdentifier> identifiers = map(registeredIdentifiers, r -> new RegisteredIdentifier(
                r.identifier(), r.type(), r.registrationAuthority(), validity(r.validFrom(), r.validTo())));
        List<AddressProperties> addressList = map(addresses, NewParty::address);
        List<Preference> preferenceList = map(preferences, NewParty::preference);
        return switch (kind) {
            case "PERSON" -> new Person(partyId,
                    personName(prefixes, givenName, middleNames, required(familyName, "familyName"), preferredName,
                            suffixes, nameUses, ValidityPeriod.ALWAYS),
                    map(otherNames, other -> personName(other.prefixes(), other.givenName(), other.middleNames(),
                            required(other.familyName(), "otherNames.familyName"), other.preferredName(),
                            other.suffixes(), other.nameUses(), validity(other.validFrom(), other.validTo()))),
                    gender == null ? IsoGender.NOT_KNOWN : gender, dateOfBirth, description, identifiers,
                    addressList, preferenceList);
            case "ORGANIZATION" -> new Organization(partyId,
                    new OrganizationName(required(name, "name"), nameUse, ValidityPeriod.ALWAYS),
                    map(otherNames, other -> new OrganizationName(required(other.name(), "otherNames.name"),
                            other.nameUse(), validity(other.validFrom(), other.validTo()))),
                    description, identifiers, addressList, preferenceList);
            default -> throw new IllegalArgumentException("kind must be PERSON or ORGANIZATION: " + kind);
        };
    }

    private static PersonName personName(List<String> prefixes, String givenName, List<String> middleNames,
            String familyName, String preferredName, List<String> suffixes, List<String> uses,
            ValidityPeriod validity) {
        return new PersonName(orEmpty(prefixes), givenName, orEmpty(middleNames), familyName, preferredName,
                orEmpty(suffixes), orEmpty(uses), validity);
    }

    private static AddressProperties address(NewAddress a) {
        ValidityPeriod validity = validity(a.validFrom(), a.validTo());
        Address address = switch (String.valueOf(a.kind())) {
            case "GEOGRAPHIC" -> new GeographicAddress(orEmpty(a.lines()), a.city(), a.regionOrState(),
                    a.zipOrPostCode(), IsoCountryCode.of(required(a.country(), "country")), validity);
            case "TELECOM" -> new TelecomAddress(a.countryCode(), a.nationalDirectDialingPrefix(), a.areaCode(),
                    a.number(), a.extension(), a.physicalType(), validity);
            case "EMAIL" -> new EmailAddress(a.emailAddress(), validity);
            case "WEB_PAGE" -> new WebPageAddress(a.url(), validity);
            default -> throw new IllegalArgumentException(
                    "an address kind must be GEOGRAPHIC, TELECOM, EMAIL or WEB_PAGE: " + a.kind());
        };
        return new AddressProperties(address, new HashSet<>(orEmpty(a.uses())));
    }

    private static Preference preference(NewPreference p) {
        NewPreferenceType t = required(p.type(), "preferences.type");
        PreferenceType type = new PreferenceType(t.name(), t.description(),
                map(t.options(), o -> new PreferenceOption(o.name(), o.description())),
                t.thing() == null ? null : Things.of(t.thing().kind(), t.thing().identifier()).orElseThrow(() ->
                        new IllegalArgumentException("a preference's thing must be one of the library's identifier"
                                + " kinds, e.g. ProductIdentifier: " + t.thing().kind())));
        PreferenceOption option = type.option(required(p.option(), "preferences.option")).orElseThrow(() ->
                new IllegalArgumentException("preference type " + type.name() + " has no option " + p.option()));
        return new Preference(type, option, p.weight() == null ? null : new Quantity(
                required(p.weight().amount(), "weight.amount"), unit(p.weight().unit())));
    }

    private static BaseUnit unit(String name) {
        BaseUnit unit = UNITS.get(name);
        if (unit == null) {
            throw new IllegalArgumentException("a weight's unit must be one of " + UNITS.keySet().stream().sorted()
                    .toList() + ": " + name);
        }
        return unit;
    }

    private static ValidityPeriod validity(Instant from, Instant to) {
        return new ValidityPeriod(from, to);
    }

    private static <T, R> List<R> map(List<T> values, Function<T, R> mapper) {
        return orEmpty(values).stream().map(mapper).toList();
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static void atMost(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new IllegalArgumentException(field + " must be at most " + max + " characters");
        }
    }

    private static <T> T required(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
