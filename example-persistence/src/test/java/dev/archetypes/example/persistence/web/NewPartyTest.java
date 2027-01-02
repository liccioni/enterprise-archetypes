package dev.archetypes.example.persistence.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.web.NewParty.NewAddress;
import dev.archetypes.example.persistence.web.NewParty.NewOption;
import dev.archetypes.example.persistence.web.NewParty.NewPreference;
import dev.archetypes.example.persistence.web.NewParty.NewPreferenceType;
import dev.archetypes.example.persistence.web.NewParty.NewQuantity;
import dev.archetypes.example.persistence.web.NewParty.NewRegisteredIdentifier;
import dev.archetypes.example.persistence.web.NewParty.NewThing;
import dev.archetypes.example.persistence.web.NewParty.OtherName;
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
import dev.archetypes.party.RegisteredIdentifier;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** How an add-party request becomes the library's party (Phase 9b). */
class NewPartyTest {

    private static final Instant FROM = Instant.parse("2000-01-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2010-01-01T00:00:00Z");

    private static NewParty person(String familyName) {
        return new NewParty(null, "PERSON", null, null, null, "Alice", null, familyName, null, null, null, null,
                null, null, null, null, null, null);
    }

    private static NewParty organization(String name) {
        return new NewParty(null, "ORGANIZATION", name, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
    }

    private static NewParty withAddress(NewAddress address) {
        return new NewParty(null, "PERSON", null, null, null, null, null, "Smith", null, null, null, null, null,
                null, null, null, List.of(address), null);
    }

    private static NewParty withPreference(NewPreference preference) {
        return new NewParty(null, "PERSON", null, null, null, null, null, "Smith", null, null, null, null, null,
                null, null, null, null, List.of(preference));
    }

    private static NewAddress address(String kind) {
        return new NewAddress(kind, List.of("1 Road"), null, null, null, "GB", null, null, null, "4960123", null,
                null, "a@example.com", "https://example.com", List.of("home"), null, null);
    }

    private static NewPreferenceType meal(NewThing thing) {
        return new NewPreferenceType("meal", null, List.of(new NewOption("vegan", null)), thing);
    }

    @Test
    void aPersonCarriesEveryDetail() {
        NewParty request = new NewParty("alice", "PERSON", null, null, List.of("Dr"), "Alice", List.of("Mary"),
                "Smith", "Ali", List.of("PhD"), List.of("legal"),
                List.of(new OtherName(null, null, null, "Alice", null, "Jones", null, null, List.of("maiden"), FROM,
                        TO)),
                IsoGender.FEMALE, LocalDate.of(1985, 3, 14), "a customer",
                List.of(new NewRegisteredIdentifier("AB123456C", "NINO", "HMRC", FROM, null)),
                List.of(new NewAddress("GEOGRAPHIC", List.of("2 Mill Road"), "Manchester", "Greater Manchester",
                                "M1 1AA", "GB", null, null, null, null, null, null, null, null, List.of("home"), null,
                                null),
                        new NewAddress("TELECOM", null, null, null, null, null, "44", "0", "161", "4960123", "12",
                                "mobile", null, null, List.of("work"), null, TO),
                        new NewAddress("EMAIL", null, null, null, null, null, null, null, null, null, null, null,
                                "alice@example.com", null, List.of("billing"), null, null),
                        new NewAddress("WEB_PAGE", null, null, null, null, null, null, null, null, null, null, null,
                                null, "https://alice.example", List.of("blog"), FROM, null)),
                List.of(new NewPreference(meal(new NewThing("ProductIdentifier", "FLIGHT-1")), "vegan",
                        new NewQuantity(new BigDecimal("8.5"), "one"))));

        Person alice = (Person) request.toParty();

        assertThat(alice.id()).isEqualTo(new PartyIdentifier("alice"));
        assertThat(alice.personName()).isEqualTo(new PersonName(List.of("Dr"), "Alice", List.of("Mary"), "Smith",
                "Ali", List.of("PhD"), List.of("legal"), ValidityPeriod.ALWAYS));
        assertThat(alice.otherPersonNames()).containsExactly(new PersonName(List.of(), "Alice", List.of(), "Jones",
                null, List.of(), List.of("maiden"), ValidityPeriod.between(FROM, TO)));
        assertThat(alice.gender()).isEqualTo(IsoGender.FEMALE);
        assertThat(alice.dateOfBirth()).isEqualTo(LocalDate.of(1985, 3, 14));
        assertThat(alice.registeredIdentifiers()).containsExactly(
                new RegisteredIdentifier("AB123456C", "NINO", "HMRC", ValidityPeriod.from(FROM)));
        assertThat(alice.addresses()).containsExactly(
                new AddressProperties(new GeographicAddress(List.of("2 Mill Road"), "Manchester",
                        "Greater Manchester", "M1 1AA", IsoCountryCode.of("GB")), Set.of("home")),
                new AddressProperties(new TelecomAddress("44", "0", "161", "4960123", "12", "mobile",
                        new ValidityPeriod(null, TO)), Set.of("work")),
                new AddressProperties(new EmailAddress("alice@example.com"), Set.of("billing")),
                new AddressProperties(new WebPageAddress("https://alice.example", ValidityPeriod.from(FROM)),
                        Set.of("blog")));
        Preference meal = alice.preferences().getFirst();
        assertThat(meal.optionName()).isEqualTo("vegan");
        assertThat(meal.type().thing()).isEqualTo(new ProductIdentifier("FLIGHT-1"));
        assertThat(meal.preferenceWeight()).isEqualTo(new Quantity(new BigDecimal("8.5"), Units.ONE));
    }

    @Test
    void aBarePersonGetsAnIdentifierAndAnUnknownGender() {
        Person bare = (Person) person("Smith").toParty();

        assertThat(bare.id().identifier()).isNotBlank();
        assertThat(bare.gender()).isEqualTo(IsoGender.NOT_KNOWN);
        assertThat(bare.otherPersonNames()).isEmpty();
        assertThat(bare.preferences()).isEmpty();
    }

    @Test
    void anOrganizationCarriesItsNamesAndAnUnweighedPreference() {
        NewParty request = new NewParty(null, "ORGANIZATION", "Acme Ltd", "legal", null, null, null, null, null,
                null, null, List.of(new OtherName("Widgets Direct", "trading", null, null, null, null, null, null,
                        null, null, null)),
                null, null, null, null, null,
                List.of(new NewPreference(meal(null), "vegan", null)));

        Organization acme = (Organization) request.toParty();

        assertThat(acme.organizationName()).isEqualTo(new OrganizationName("Acme Ltd", "legal",
                ValidityPeriod.ALWAYS));
        assertThat(acme.otherOrganizationNames()).containsExactly(new OrganizationName("Widgets Direct", "trading",
                ValidityPeriod.ALWAYS));
        assertThat(acme.preferences().getFirst().preferenceWeight()).isNull();
        assertThat(acme.preferences().getFirst().type().thing()).isNull();
    }

    @Test
    void theKindAndNameAreRequired() {
        assertThatThrownBy(() -> organization(null).toParty()).hasMessage("name is required");
        assertThatThrownBy(() -> person(null).toParty()).hasMessage("familyName is required");
        NewParty noKind = new NewParty(null, null, "x", null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
        assertThatThrownBy(noKind::toParty).hasMessage("kind must be PERSON or ORGANIZATION");
        NewParty robot = new NewParty(null, "ROBOT", "x", null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
        assertThatThrownBy(robot::toParty).hasMessage("kind must be PERSON or ORGANIZATION: ROBOT");
    }

    @Test
    void otherNamesNeedTheirOwnName() {
        OtherName nameless = new OtherName(null, null, null, null, null, null, null, null, null, null, null);
        NewParty org = new NewParty(null, "ORGANIZATION", "Acme", null, null, null, null, null, null, null, null,
                List.of(nameless), null, null, null, null, null, null);
        NewParty person = new NewParty(null, "PERSON", null, null, null, null, null, "Smith", null, null, null,
                List.of(nameless), null, null, null, null, null, null);

        assertThatThrownBy(org::toParty).hasMessage("otherNames.name is required");
        assertThatThrownBy(person::toParty).hasMessage("otherNames.familyName is required");
    }

    @Test
    void oversizedFieldsAreRefused() {
        String long2001 = "x".repeat(2001);
        assertThatThrownBy(() -> organization("x".repeat(501)).toParty()).hasMessageContaining("name must be at most");
        assertThatThrownBy(() -> person("x".repeat(201)).toParty()).hasMessageContaining("familyName must be at most");
        NewParty longGiven = new NewParty(null, "PERSON", null, null, null, "x".repeat(201), null, "Smith", null,
                null, null, null, null, null, null, null, null, null);
        assertThatThrownBy(longGiven::toParty).hasMessageContaining("givenName must be at most");
        NewParty longDescription = new NewParty(null, "PERSON", null, null, null, null, null, "Smith", null, null,
                null, null, null, null, long2001, null, null, null);
        assertThatThrownBy(longDescription::toParty).hasMessageContaining("description must be at most");
    }

    @Test
    void addressesAreCheckedByKind() {
        assertThatThrownBy(() -> withAddress(address("PIGEON")).toParty())
                .hasMessageContaining("GEOGRAPHIC, TELECOM, EMAIL or WEB_PAGE: PIGEON");
        assertThatThrownBy(() -> withAddress(address(null)).toParty())
                .hasMessageContaining("GEOGRAPHIC, TELECOM, EMAIL or WEB_PAGE: null");
        NewAddress noCountry = new NewAddress("GEOGRAPHIC", List.of("1 Road"), null, null, null, null, null, null,
                null, null, null, null, null, null, List.of("home"), null, null);
        assertThatThrownBy(() -> withAddress(noCountry).toParty()).hasMessage("country is required");
        NewAddress noLines = new NewAddress("GEOGRAPHIC", null, null, null, null, "GB", null, null, null, null, null,
                null, null, null, List.of("home"), null, null);
        assertThatThrownBy(() -> withAddress(noLines).toParty()).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void preferencesAreChecked() {
        assertThatThrownBy(() -> withPreference(new NewPreference(null, "vegan", null)).toParty())
                .hasMessage("preferences.type is required");
        assertThatThrownBy(() -> withPreference(new NewPreference(meal(null), null, null)).toParty())
                .hasMessage("preferences.option is required");
        assertThatThrownBy(() -> withPreference(new NewPreference(meal(null), "halal", null)).toParty())
                .hasMessage("preference type meal has no option halal");
        assertThatThrownBy(() -> withPreference(new NewPreference(meal(new NewThing("Mystery", "m")), "vegan",
                null)).toParty())
                .hasMessageContaining("library's identifier kinds, e.g. ProductIdentifier: Mystery");
        assertThatThrownBy(() -> withPreference(new NewPreference(meal(null), "vegan",
                new NewQuantity(BigDecimal.ONE, "furlong"))).toParty())
                .hasMessageContaining("a weight's unit must be one of [ampere, candela,")
                .hasMessageEndingWith(": furlong");
        assertThatThrownBy(() -> withPreference(new NewPreference(meal(null), "vegan",
                new NewQuantity(null, "one"))).toParty())
                .hasMessage("weight.amount is required");
    }
}
