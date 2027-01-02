package dev.archetypes.example.persistence.party;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.party.AddressProperties;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.IsoGender;
import dev.archetypes.party.Organization;
import dev.archetypes.party.OrganizationName;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.Person;
import dev.archetypes.party.PersonName;
import dev.archetypes.party.Preference;
import dev.archetypes.party.PreferenceOption;
import dev.archetypes.party.PreferenceType;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.quantity.DerivedUnit;
import dev.archetypes.quantity.DerivedUnitTerm;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import dev.archetypes.party.RegisteredIdentifier;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Parties with every field set, and with every nullable field unset. */
final class PartyFixtures {

    static final Instant FROM = Instant.parse("2020-01-01T00:00:00.123456789Z");
    static final Instant TO = Instant.parse("2030-06-30T23:59:59.987654321Z");

    private PartyFixtures() {}

    /** One address of every kind, with every nullable field set and a bounded validity. */
    static List<AddressProperties> everyAddressKind() {
        IsoCountryCode germany = new IsoCountryCode("DE", "Germany", "DEU", "276", "Federal Republic of Germany",
                "where the office is");
        return List.of(
                new AddressProperties(new GeographicAddress(List.of("Unter den Linden 1", "Hinterhaus"), "Berlin",
                        "Berlin", "10117", germany, ValidityPeriod.between(FROM, TO)), Set.of("head office", "billing")),
                new AddressProperties(new TelecomAddress("49", "0", "30", "1234567", "12", "landline",
                        ValidityPeriod.from(FROM)), Set.of("switchboard")),
                new AddressProperties(new EmailAddress("hello@example.com", new ValidityPeriod(null, TO)),
                        Set.of("enquiries")),
                new AddressProperties(new WebPageAddress("https://example.com/about", ValidityPeriod.ALWAYS),
                        Set.of("website")));
    }

    /** One address of every kind, with every nullable field unset. */
    static List<AddressProperties> sparseAddresses() {
        return List.of(
                new AddressProperties(new GeographicAddress(List.of("1 Factory Lane"), null, null, null,
                        new IsoCountryCode("GB", "United Kingdom")), Set.of("home")),
                new AddressProperties(new TelecomAddress(null, null, null, "4960000", null, null), Set.of("mobile")),
                new AddressProperties(new EmailAddress("bob@example.com"), Set.of("personal")),
                new AddressProperties(new WebPageAddress("https://bob.example"), Set.of("blog")));
    }

    static Person fullPerson() {
        PersonName legal = new PersonName(List.of("Dr", "Prof"), "Alice", List.of("Mary", "Jane"), "Smith", "Ali",
                List.of("PhD"), List.of("legal"), ValidityPeriod.from(FROM));
        PersonName maiden = new PersonName(List.of(), "Alice", List.of(), "Jones", null, List.of(), List.of("maiden"),
                ValidityPeriod.between(FROM, TO));
        return new Person(new PartyIdentifier("alice"), legal, List.of(maiden, PersonName.of(null, "Smithy")),
                IsoGender.FEMALE, LocalDate.of(1985, 3, 14), "our best customer",
                List.of(new RegisteredIdentifier("AB123456C", "NINO", "HMRC", ValidityPeriod.from(FROM)),
                        new RegisteredIdentifier("123456789", null, "UKPA", ValidityPeriod.ALWAYS)),
                everyAddressKind(), everyPreferenceShape());
    }

    /** Preferences with and without descriptions, things and weights, weighed in base and derived units. */
    static List<Preference> everyPreferenceShape() {
        PreferenceOption vegetarian = new PreferenceOption("vegetarian", "no meat or fish");
        PreferenceOption vegan = new PreferenceOption("vegan", null);
        PreferenceType meal = new PreferenceType("meal", "the meal served on a flight", List.of(vegetarian, vegan),
                new ProductIdentifier("flight-123"));
        PreferenceOption email = new PreferenceOption("email", null);
        PreferenceType contact = new PreferenceType("contact by", null, List.of(email), null);
        PreferenceOption brisk = new PreferenceOption("brisk", null);
        PreferenceType pace = new PreferenceType("walking pace", null, List.of(brisk), null);
        DerivedUnit metersPerSecond = (DerivedUnit) DerivedUnit.of(List.of(new DerivedUnitTerm(Units.METER, 1),
                new DerivedUnitTerm(Units.SECOND, -1)));
        return List.of(new Preference(meal, vegan, new Quantity(new BigDecimal("8.50"), Units.ONE)),
                new Preference(contact, email),
                new Preference(pace, brisk, new Quantity(new BigDecimal("1.4"), metersPerSecond)));
    }

    static Person sparsePerson() {
        return new Person(new PartyIdentifier("bob"), PersonName.of(null, "Jones"), List.of(), IsoGender.NOT_KNOWN,
                null, null, List.of(), sparseAddresses());
    }

    static Organization fullOrganization() {
        return new Organization(new PartyIdentifier("acme"),
                new OrganizationName("Acme Ltd", "legal", ValidityPeriod.from(FROM)),
                List.of(new OrganizationName("Widgets Direct", "trading", ValidityPeriod.between(FROM, TO)),
                        OrganizationName.of("Acme Widgets")),
                "makes widgets",
                List.of(new RegisteredIdentifier("GB123456789", "VAT", "HMRC", ValidityPeriod.between(FROM, TO))),
                everyAddressKind(),
                List.of(new Preference(new PreferenceType("account manager", null,
                        List.of(new PreferenceOption("named", null)), new PartyRoleIdentifier("acme-as-customer")),
                        new PreferenceOption("named", null), new Quantity(BigDecimal.TEN, Units.MAN_HOUR))));
    }

    static Organization sparseOrganization() {
        return Organization.of(new PartyIdentifier("acme-trading"), OrganizationName.of("Acme Trading"));
    }
}
